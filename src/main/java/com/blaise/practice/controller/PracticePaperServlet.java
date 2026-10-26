package com.blaise.practice.controller;

import com.blaise.practice.model.Practice;
import com.blaise.practice.model.QuestionQuery;
import com.blaise.practice.model.QuestionStatus;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.model.RandomQuota;
import com.blaise.practice.service.BizException;
import com.blaise.practice.service.KnowledgePointService;
import com.blaise.practice.service.PracticeService;
import com.blaise.practice.service.QuestionService;
import com.blaise.practice.service.RandomAssembler;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 教师组卷：从题库挑题、按配额随机抽题、改分值、调整顺序、移除题目。只对草稿有效，
 * 状态和归属在 PracticeService 里锁住练习后校验。
 */
@WebServlet(urlPatterns = {"/teacher/practices/pick", "/teacher/practices/add", "/teacher/practices/random",
        "/teacher/practices/scores", "/teacher/practices/move", "/teacher/practices/remove"})
public class PracticePaperServlet extends HttpServlet {

    private static final String PICK_PATH = "/teacher/practices/pick";

    private final PracticeService practiceService = new PracticeService();
    private final QuestionService questionService = new QuestionService();
    private final KnowledgePointService kpService = new KnowledgePointService();

    static String editPath(long id) {
        return "/teacher/practices/edit?id=" + id;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        long teacherId = WebUtil.currentUser(req).getId();
        try {
            switch (req.getServletPath()) {
                case PICK_PATH -> {
                    Practice p = requireDraft(req, resp, teacherId);
                    if (p != null) {
                        pick(req, resp, p, teacherId);
                    }
                }
                case "/teacher/practices/random" -> {
                    Practice p = requireDraft(req, resp, teacherId);
                    if (p != null) {
                        showRandom(req, resp, p, List.of(new RandomQuota()), null, List.of());
                    }
                }
                default -> throw new BizException(405, "请求方式不对");
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        long teacherId = WebUtil.currentUser(req).getId();
        long id = WebUtil.requireLong(req, "id");
        try {
            switch (req.getServletPath()) {
                case "/teacher/practices/add" -> add(req, resp, id, teacherId);
                case "/teacher/practices/random" -> random(req, resp, id, teacherId);
                case "/teacher/practices/scores" -> {
                    Map<Integer, String> scores = new LinkedHashMap<>();
                    req.getParameterMap().forEach((name, values) -> {
                        if (name.startsWith("score")) {
                            scores.put(parseSeq(name.substring("score".length())), values[0]);
                        }
                    });
                    PracticeServlet.act(req, () -> practiceService.updateScores(id, teacherId, scores), "已保存分值");
                    WebUtil.redirect(req, resp, editPath(id) + "#paper");
                }
                case "/teacher/practices/move" -> {
                    int seq = requireSeq(req);
                    boolean up = "up".equals(req.getParameter("dir"));
                    PracticeServlet.act(req, () -> practiceService.move(id, teacherId, seq, up), null);
                    // 回到列表时高亮移动后的那一行
                    WebUtil.redirect(req, resp, editPath(id) + "#pq-" + Math.max(1, up ? seq - 1 : seq + 1));
                }
                case "/teacher/practices/remove" -> {
                    int seq = requireSeq(req);
                    PracticeServlet.act(req, () -> practiceService.remove(id, teacherId, seq), "已从试卷移除第 " + seq + " 题");
                    WebUtil.redirect(req, resp, editPath(id) + "#paper");
                }
                default -> doGet(req, resp);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    /** 从题库挑题：复用题库的分页筛选，只列本课程已启用的题。 */
    private void pick(HttpServletRequest req, HttpServletResponse resp, Practice p, long teacherId)
            throws SQLException, ServletException, IOException {
        QuestionQuery query = new QuestionQuery();
        query.setCourseId(p.getCourseId());
        query.setStatus(QuestionStatus.ENABLED);
        query.setKpId(WebUtil.paramLong(req, "kpId"));
        query.setType(WebUtil.paramEnum(req, "type", QuestionType.class));
        query.setDifficulty(WebUtil.paramInt(req, "difficulty"));
        query.setKeyword(WebUtil.param(req, "keyword"));
        Integer page = WebUtil.paramInt(req, "page");
        query.setPage(page == null ? 1 : page);

        req.setAttribute("p", p);
        req.setAttribute("query", query);
        req.setAttribute("page", questionService.page(query, teacherId));
        req.setAttribute("inPaper", practiceService.questionIds(p.getId()));
        req.setAttribute("kps", kpService.listByCourse(p.getCourseId()));
        req.setAttribute("types", QuestionType.values());
        String qs = req.getQueryString();
        req.setAttribute("back", PICK_PATH + (qs == null ? "?id=" + p.getId() : "?" + qs));
        WebUtil.forward(req, resp, "teacher/practice-pick");
    }

    private void add(HttpServletRequest req, HttpServletResponse resp, long id, long teacherId) throws IOException {
        String[] values = req.getParameterValues("qid");
        List<Long> ids = new ArrayList<>();
        if (values != null) {
            for (String v : values) {
                ids.add(parseId(v));
            }
        }
        String back = req.getParameter("back");
        String backPath = back != null && back.startsWith(PICK_PATH + "?") ? back : PICK_PATH + "?id=" + id;
        if (ids.isEmpty()) {
            WebUtil.flash(req, "error", "还没有勾选题目");
            WebUtil.redirect(req, resp, backPath);
            return;
        }
        try {
            int added = practiceService.addQuestions(id, teacherId, ids);
            int skipped = ids.size() - added;
            WebUtil.flash(req, "success", "已加入 " + added + " 道题"
                    + (skipped > 0 ? "，" + skipped + " 道已在试卷里或刚被停用，没有加入" : ""));
        } catch (BizException e) {
            if (e.getHttpStatus() != 400) {
                throw e;
            }
            WebUtil.flash(req, "error", e.getMessage());
        }
        WebUtil.redirect(req, resp, backPath);
    }

    private void random(HttpServletRequest req, HttpServletResponse resp, long id, long teacherId)
            throws SQLException, ServletException, IOException {
        List<RandomQuota> quotas = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        String intro = null;
        readQuotas(req, quotas, errors);

        if (errors.isEmpty()) {
            try {
                RandomAssembler.Result result = practiceService.randomAdd(id, teacherId, quotas);
                if (result.isOk()) {
                    WebUtil.flash(req, "success", "已随机抽取 " + result.getPicked().size() + " 道题加入试卷");
                    WebUtil.redirect(req, resp, editPath(id) + "#paper");
                    return;
                }
                errors.addAll(result.getShortfalls());
                intro = "题量不够，这次一道都没有加。可以减少数量、放宽题型或难度，或者先去题库补题：";
            } catch (BizException e) {
                if (e.getHttpStatus() != 400) {
                    throw e;
                }
                errors.add(e.getMessage());
            }
        }
        Practice p = practiceService.require(id, teacherId);
        if (intro == null && errors.size() > 1) {
            intro = "有 " + errors.size() + " 处需要修改：";
        }
        showRandom(req, resp, p, quotas.isEmpty() ? List.of(new RandomQuota()) : quotas, intro, errors);
    }

    /** 表单里每条规则是一行：kpId、type、difficulty、count 同名参数按顺序对应。整行没填的跳过。 */
    private static void readQuotas(HttpServletRequest req, List<RandomQuota> quotas, List<String> errors) {
        String[] kpIds = values(req, "kpId");
        String[] types = values(req, "type");
        String[] difficulties = values(req, "difficulty");
        String[] counts = values(req, "count");
        int rows = Math.max(kpIds.length, counts.length);
        for (int i = 0; i < rows; i++) {
            String kp = at(kpIds, i);
            String count = at(counts, i);
            if (kp.isEmpty() && count.isEmpty()) {
                continue;
            }
            RandomQuota q = new RandomQuota();
            q.setType(QuestionType.parse(at(types, i)));
            String d = at(difficulties, i);
            q.setDifficulty(d.matches("[123]") ? Integer.valueOf(d) : null);
            int row = quotas.size() + 1;
            if (kp.isEmpty()) {
                errors.add("第 " + row + " 条规则没有选知识点");
            } else {
                q.setKpId(parseId(kp));
            }
            if (!count.matches("\\d{1,3}") || Integer.parseInt(count) < 1) {
                errors.add("第 " + row + " 条规则的数量要填正整数");
            } else {
                q.setCount(Integer.parseInt(count));
            }
            quotas.add(q);
        }
        if (quotas.isEmpty()) {
            errors.add("至少填一条抽题规则：选知识点，再填要抽几道");
        }
    }

    private void showRandom(HttpServletRequest req, HttpServletResponse resp, Practice p,
                            List<RandomQuota> quotas, String errorIntro, List<String> errors)
            throws SQLException, ServletException, IOException {
        req.setAttribute("p", p);
        req.setAttribute("quotas", quotas);
        req.setAttribute("errorIntro", errorIntro);
        req.setAttribute("errors", errors);
        req.setAttribute("kps", kpService.listByCourse(p.getCourseId()));
        req.setAttribute("types", QuestionType.values());
        req.setAttribute("availability", practiceService.availability(p.getCourseId(), p.getId()));
        WebUtil.forward(req, resp, "teacher/practice-random");
    }

    /** 挑题、抽题页面只对草稿开放；已发布的回详情页并说明原因，返回 null。 */
    private Practice requireDraft(HttpServletRequest req, HttpServletResponse resp, long teacherId)
            throws SQLException, IOException {
        Practice p = practiceService.require(WebUtil.requireLong(req, "id"), teacherId);
        if (p.isDraft()) {
            return p;
        }
        WebUtil.flash(req, "error", PracticeService.notEditableMessage(p.getStatus()));
        WebUtil.redirect(req, resp, editPath(p.getId()));
        return null;
    }

    private static int requireSeq(HttpServletRequest req) {
        Integer seq = WebUtil.paramInt(req, "seq");
        if (seq == null) {
            throw new BizException("缺少参数 seq");
        }
        return seq;
    }

    private static String[] values(HttpServletRequest req, String name) {
        String[] v = req.getParameterValues(name);
        return v == null ? new String[0] : v;
    }

    private static String at(String[] arr, int i) {
        return i < arr.length && arr[i] != null ? arr[i].strip() : "";
    }

    private static long parseId(String s) {
        try {
            return Long.parseLong(s.strip());
        } catch (NumberFormatException e) {
            throw new BizException("参数格式不对");
        }
    }

    private static int parseSeq(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw new BizException("参数格式不对");
        }
    }
}
