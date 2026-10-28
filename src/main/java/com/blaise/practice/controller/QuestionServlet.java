package com.blaise.practice.controller;

import com.blaise.practice.model.Course;
import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionOption;
import com.blaise.practice.model.QuestionQuery;
import com.blaise.practice.model.QuestionStatus;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.service.BizException;
import com.blaise.practice.service.CourseService;
import com.blaise.practice.service.KnowledgePointService;
import com.blaise.practice.service.QuestionService;
import com.blaise.practice.util.QuestionCodec;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 教师：题库列表（分页筛选）、新建 / 编辑、启用 / 停用、删除。 */
@WebServlet(urlPatterns = {"/teacher/questions", "/teacher/questions/new", "/teacher/questions/edit",
        "/teacher/questions/save", "/teacher/questions/status", "/teacher/questions/delete"})
public class QuestionServlet extends HttpServlet {

    private static final String LIST_PATH = "/teacher/questions";

    private final QuestionService questionService = new QuestionService();
    private final CourseService courseService = new CourseService();
    private final KnowledgePointService kpService = new KnowledgePointService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        long teacherId = WebUtil.currentUser(req).getId();
        try {
            switch (req.getServletPath()) {
                case LIST_PATH -> list(req, resp, teacherId);
                case "/teacher/questions/new" -> {
                    Question q = new Question();
                    q.setCourseId(WebUtil.paramLong(req, "courseId"));
                    q.setKpId(WebUtil.paramLong(req, "kpId"));
                    QuestionType type = WebUtil.paramEnum(req, "type", QuestionType.class);
                    q.setType(type == null ? QuestionType.SINGLE : type);
                    showForm(req, resp, q, Map.of(), teacherId);
                }
                case "/teacher/questions/edit" -> {
                    Question q = questionService.require(WebUtil.requireLong(req, "id"), teacherId);
                    showForm(req, resp, q, Map.of(), teacherId);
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
        try {
            switch (req.getServletPath()) {
                case "/teacher/questions/save" -> save(req, resp, teacherId);
                case "/teacher/questions/status" -> changeStatus(req, resp, teacherId);
                case "/teacher/questions/delete" -> delete(req, resp, teacherId);
                default -> doGet(req, resp);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private void list(HttpServletRequest req, HttpServletResponse resp, long teacherId)
            throws SQLException, ServletException, IOException {
        QuestionQuery query = new QuestionQuery();
        query.setCourseId(WebUtil.paramLong(req, "courseId"));
        query.setKpId(WebUtil.paramLong(req, "kpId"));
        query.setType(WebUtil.paramEnum(req, "type", QuestionType.class));
        query.setDifficulty(WebUtil.paramInt(req, "difficulty"));
        query.setStatus(WebUtil.paramEnum(req, "status", QuestionStatus.class));
        query.setKeyword(WebUtil.param(req, "keyword"));
        Integer page = WebUtil.paramInt(req, "page");
        query.setPage(page == null ? 1 : page);
        if (query.getCourseId() == null) {
            // 知识点筛选只在选定课程后才有意义
            query.setKpId(null);
        }

        req.setAttribute("query", query);
        req.setAttribute("courses", courseService.listByTeacher(teacherId));
        req.setAttribute("page", questionService.page(query, teacherId));
        if (query.getCourseId() != null) {
            req.setAttribute("kps", kpService.listByCourse(query.getCourseId()));
        }
        req.setAttribute("types", QuestionType.values());
        req.setAttribute("statuses", QuestionStatus.values());
        // 列表页的完整地址，改状态、删除后回到同一页同一筛选条件
        String qs = req.getQueryString();
        req.setAttribute("back", LIST_PATH + (qs == null ? "" : "?" + qs));
        WebUtil.forward(req, resp, "teacher/questions");
    }

    private void save(HttpServletRequest req, HttpServletResponse resp, long teacherId)
            throws SQLException, ServletException, IOException {
        Question q = fromForm(req);
        boolean isNew = q.getId() == null;
        Map<String, String> errors = questionService.save(q, teacherId);
        if (!errors.isEmpty()) {
            showForm(req, resp, q, errors, teacherId);
            return;
        }
        if ("new".equals(req.getParameter("next"))) {
            WebUtil.flash(req, "success", "已保存，继续录入下一题");
            WebUtil.redirect(req, resp, "/teacher/questions/new?courseId=" + q.getCourseId()
                    + "&kpId=" + q.getKpId() + "&type=" + q.getType().name());
            return;
        }
        WebUtil.flash(req, "success", isNew ? "已添加题目" : "已保存修改");
        // 带上锚点，回到列表时刚保存的那一行会闪一下
        WebUtil.redirect(req, resp, safeBack(req.getParameter("back"), q.getCourseId()) + "#q-" + q.getId());
    }

    private void changeStatus(HttpServletRequest req, HttpServletResponse resp, long teacherId)
            throws SQLException, IOException {
        long id = WebUtil.requireLong(req, "id");
        QuestionStatus target = WebUtil.paramEnum(req, "status", QuestionStatus.class);
        if (target == null) {
            throw new BizException("参数 status 格式不对");
        }
        try {
            questionService.changeStatus(id, teacherId, target);
            WebUtil.flash(req, "success", target == QuestionStatus.DISABLED
                    ? "已停用，组卷时不会再抽到这道题" : "已改为“" + target.getLabel() + "”");
        } catch (BizException e) {
            flashError(req, e);
        }
        WebUtil.redirect(req, resp, safeBack(req.getParameter("back"), null) + "#q-" + id);
    }

    private void delete(HttpServletRequest req, HttpServletResponse resp, long teacherId)
            throws SQLException, IOException {
        try {
            questionService.delete(WebUtil.requireLong(req, "id"), teacherId);
            WebUtil.flash(req, "success", "已删除题目");
        } catch (BizException e) {
            flashError(req, e);
        }
        WebUtil.redirect(req, resp, safeBack(req.getParameter("back"), null));
    }

    private void showForm(HttpServletRequest req, HttpServletResponse resp, Question q, Map<String, String> errors,
                          long teacherId) throws SQLException, ServletException, IOException {
        List<Course> courses = courseService.listByTeacher(teacherId);
        if (q.getId() == null && q.getCourseId() == null && !courses.isEmpty()) {
            q.setCourseId(courses.get(0).getId());
        }
        req.setAttribute("q", q);
        req.setAttribute("errors", errors);
        req.setAttribute("courses", courses);
        req.setAttribute("kps", kpService.listByTeacher(teacherId));
        req.setAttribute("types", QuestionType.values());
        req.setAttribute("optionRows", optionRows(q));
        String back = req.getParameter("back");
        req.setAttribute("back", back != null && (back.startsWith(LIST_PATH) || isAiReview(back)) ? back : null);
        WebUtil.forward(req, resp, "teacher/question-form");
    }

    /** 表单固定显示 A–F 六行选项，已有的选项填进去。 */
    private static List<QuestionOption> optionRows(Question q) {
        List<QuestionOption> existing = q.getOptions();
        List<QuestionOption> rows = new ArrayList<>();
        for (int i = 0; i < QuestionCodec.MAX_OPTIONS; i++) {
            String text = i < existing.size() ? existing.get(i).getText() : "";
            rows.add(new QuestionOption(QuestionCodec.OPTION_KEYS.get(i), text));
        }
        return rows;
    }

    /** 表单字段 → 题目。答案的格式按题型取不同的输入框。 */
    private static Question fromForm(HttpServletRequest req) {
        Question q = new Question();
        q.setId(WebUtil.paramLong(req, "id"));
        q.setCourseId(WebUtil.paramLong(req, "courseId"));
        q.setKpId(WebUtil.paramLong(req, "kpId"));
        q.setType(WebUtil.paramEnum(req, "type", QuestionType.class));
        Integer difficulty = WebUtil.paramInt(req, "difficulty");
        q.setDifficulty(difficulty == null ? 2 : difficulty);
        q.setStem(trim(req.getParameter("stem")));
        q.setAnalysis(trim(req.getParameter("analysis")));

        List<String> texts = new ArrayList<>();
        for (String key : QuestionCodec.OPTION_KEYS) {
            texts.add(req.getParameter("option" + key));
        }
        q.setOptionsJson(QuestionCodec.toOptionsJson(QuestionCodec.buildOptions(texts)));

        if (q.getType() != null) {
            switch (q.getType()) {
                case SINGLE, MULTIPLE -> {
                    String[] keys = req.getParameterValues("answerKey");
                    q.setAnswer(keys == null ? "" : QuestionCodec.normalizeChoiceAnswer(String.join(",", keys)));
                }
                case JUDGE -> q.setAnswer(WebUtil.param(req, "answerJudge"));
                case BLANK -> q.setAnswer(QuestionCodec.blankLinesToJson(req.getParameter("answerBlank")));
                case SHORT -> q.setAnswer(trim(req.getParameter("answerShort")));
            }
        }
        return q;
    }

    /** 只允许回到题库列表或 AI 出题审核页，防止 back 参数被改成站外地址（开放重定向）。 */
    private static String safeBack(String back, Long courseId) {
        if (back != null && (back.equals(LIST_PATH) || back.startsWith(LIST_PATH + "?") || isAiReview(back))) {
            return back;
        }
        return courseId == null ? LIST_PATH
                : LIST_PATH + "?courseId=" + URLEncoder.encode(courseId.toString(), StandardCharsets.UTF_8);
    }

    /** 从 AI 出题审核页点“修改”进来的，保存后回到那里继续审核。 */
    private static boolean isAiReview(String back) {
        return back.equals(AiQuestionServlet.PAGE_PATH) || back.startsWith(AiQuestionServlet.PAGE_PATH + "?");
    }

    private static void flashError(HttpServletRequest req, BizException e) {
        if (e.getHttpStatus() != 400) {
            throw e;
        }
        WebUtil.flash(req, "error", e.getMessage());
    }

    private static String trim(String s) {
        return s == null ? null : s.strip();
    }
}
