package com.blaise.practice.controller;

import com.blaise.practice.service.BizException;
import com.blaise.practice.service.ShortAnswerService;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;

/**
 * 教师：简答题复核（M5）。首页列出有待复核答卷的练习；进入一次练习，按题逐份给分、采纳 AI 建议分、
 * 一键采纳全部建议、AI 生成失败时重新生成。全部复核完，答卷和练习自动出分（{@link ShortAnswerService}）。
 */
@WebServlet(urlPatterns = {"/teacher/grading", "/teacher/grading/practice", "/teacher/grading/score",
        "/teacher/grading/adopt-all", "/teacher/grading/retry"})
public class ReviewServlet extends HttpServlet {

    private final ShortAnswerService service = new ShortAnswerService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        long teacherId = WebUtil.currentUser(req).getId();
        try {
            switch (req.getServletPath()) {
                case "/teacher/grading" -> {
                    req.setAttribute("rows", service.overview(teacherId));
                    WebUtil.forward(req, resp, "teacher/grading");
                }
                case "/teacher/grading/practice" -> {
                    req.setAttribute("view", service.page(WebUtil.requireLong(req, "id"), teacherId));
                    WebUtil.forward(req, resp, "teacher/grading-practice");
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
                case "/teacher/grading/score" -> score(req, resp, teacherId);
                case "/teacher/grading/adopt-all" -> {
                    long practiceId = WebUtil.requireLong(req, "practiceId");
                    int n = service.adoptAll(practiceId, teacherId);
                    WebUtil.flash(req, n > 0 ? "success" : "info",
                            n > 0 ? "已按 AI 建议分给 " + n + " 份答案打分" : "没有可以采纳的 AI 建议");
                    WebUtil.redirect(req, resp, practicePath(practiceId));
                }
                case "/teacher/grading/retry" -> {
                    long practiceId = WebUtil.requireLong(req, "practiceId");
                    long id = WebUtil.requireLong(req, "id");
                    PracticeServlet.act(req, run(() -> service.retryAi(id, teacherId)), "已重新排队，稍后刷新查看 AI 建议");
                    WebUtil.redirect(req, resp, practicePath(practiceId) + "#a-" + id);
                }
                default -> doGet(req, resp);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    /** 打分（“采纳 AI 建议”按钮提交的就是建议分）。成功或出错都回到这份答案的位置。 */
    private void score(HttpServletRequest req, HttpServletResponse resp, long teacherId) throws IOException {
        long id = WebUtil.requireLong(req, "id");
        long practiceId = WebUtil.requireLong(req, "practiceId");
        // “采纳 AI 建议”按钮带着建议分（name=adopt），否则取输入框
        String adopt = req.getParameter("adopt");
        String score = adopt != null ? adopt : req.getParameter("score");
        String student = WebUtil.param(req, "student");
        PracticeServlet.act(req, () -> service.score(id, teacherId, score),
                student == null ? "已保存得分" : "已保存 " + student + " 的得分");
        WebUtil.redirect(req, resp, practicePath(practiceId) + "#a-" + id);
    }

    static String practicePath(long practiceId) {
        return "/teacher/grading/practice?id=" + practiceId;
    }

    /** 把会抛 SQLException 的操作包成 Runnable，交给 {@link PracticeServlet#act}。 */
    private static Runnable run(SqlAction action) {
        return () -> {
            try {
                action.run();
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
        };
    }

    @FunctionalInterface
    private interface SqlAction {
        void run() throws SQLException;
    }
}
