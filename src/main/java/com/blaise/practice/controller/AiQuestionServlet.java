package com.blaise.practice.controller;

import com.blaise.practice.model.Course;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.service.AiQuestionService;
import com.blaise.practice.service.AiService;
import com.blaise.practice.service.BizException;
import com.blaise.practice.service.CourseService;
import com.blaise.practice.service.KnowledgePointService;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

/**
 * 教师：AI 出题与审核（M5）。上面是出题表单（或正在出题的进度），下面是待审核的题，逐题通过、修改或驳回。
 * AI_ENABLED=false 时整个页面当作不存在（导航里也不显示）。
 */
@WebServlet(urlPatterns = {"/teacher/ai", "/teacher/ai/generate", "/teacher/ai/review"})
public class AiQuestionServlet extends HttpServlet {

    static final String PAGE_PATH = "/teacher/ai";

    private final AiQuestionService service = new AiQuestionService();
    private final CourseService courseService = new CourseService();
    private final KnowledgePointService kpService = new KnowledgePointService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        AiService.requireEnabled();
        if (!PAGE_PATH.equals(req.getServletPath())) {
            throw new BizException(405, "请求方式不对");
        }
        long teacherId = WebUtil.currentUser(req).getId();
        try {
            List<Course> courses = courseService.listByTeacher(teacherId);
            req.setAttribute("courses", courses);
            req.setAttribute("kps", kpService.listByTeacher(teacherId));
            req.setAttribute("types", QuestionType.values());
            req.setAttribute("maxCount", AiQuestionService.MAX_COUNT);
            req.setAttribute("job", service.job(WebUtil.param(req, "job"), teacherId));
            Integer page = WebUtil.paramInt(req, "page");
            req.setAttribute("page", service.pending(teacherId, page == null ? 1 : page));
            req.setAttribute("adoption", service.adoption(teacherId));
            // 上次提交的选项，出完题回来还是这几个
            req.setAttribute("form", new Form(WebUtil.paramLong(req, "kpId"), WebUtil.paramEnum(req, "type", QuestionType.class),
                    WebUtil.paramInt(req, "difficulty"), WebUtil.paramInt(req, "count")));
            WebUtil.forward(req, resp, "teacher/ai");
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        AiService.requireEnabled();
        long teacherId = WebUtil.currentUser(req).getId();
        try {
            switch (req.getServletPath()) {
                case "/teacher/ai/generate" -> generate(req, resp);
                case "/teacher/ai/review" -> {
                    long id = WebUtil.requireLong(req, "id");
                    boolean approve = "approve".equals(req.getParameter("decision"));
                    try {
                        service.review(id, teacherId, approve);
                        WebUtil.flash(req, "success", approve ? "已通过，这道题进入题库，可以组卷了" : "已驳回");
                    } catch (BizException e) {
                        if (e.getHttpStatus() != 400) {
                            throw e;
                        }
                        WebUtil.flash(req, "error", e.getMessage());
                    }
                    WebUtil.redirect(req, resp, PAGE_PATH);
                }
                default -> doGet(req, resp);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private void generate(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        Long kpId = WebUtil.paramLong(req, "kpId");
        QuestionType type = WebUtil.paramEnum(req, "type", QuestionType.class);
        Integer difficulty = WebUtil.paramInt(req, "difficulty");
        Integer count = WebUtil.paramInt(req, "count");
        String keep = "kpId=" + (kpId == null ? "" : kpId) + "&type=" + (type == null ? "" : type.name())
                + "&difficulty=" + (difficulty == null ? "" : difficulty) + "&count=" + (count == null ? "" : count);
        try {
            if (kpId == null) {
                throw new BizException("请选择知识点");
            }
            String jobId = service.start(kpId, type, difficulty == null ? 2 : difficulty, count == null ? 5 : count,
                    WebUtil.currentUser(req));
            WebUtil.redirect(req, resp, PAGE_PATH + "?job=" + jobId + "&" + keep);
        } catch (BizException e) {
            if (e.getHttpStatus() != 400 && e.getHttpStatus() != 429 && e.getHttpStatus() != 503) {
                throw e;
            }
            WebUtil.flash(req, "error", e.getMessage());
            WebUtil.redirect(req, resp, PAGE_PATH + "?" + keep);
        }
    }

    /** 出题表单的回显值。 */
    public record Form(Long kpId, QuestionType type, Integer difficulty, Integer count) {
        public Long getKpId() {
            return kpId;
        }

        public QuestionType getType() {
            return type == null ? QuestionType.SINGLE : type;
        }

        public int getDifficulty() {
            return difficulty == null ? 2 : difficulty;
        }

        public int getCount() {
            return count == null ? 5 : count;
        }
    }
}
