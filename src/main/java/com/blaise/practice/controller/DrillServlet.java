package com.blaise.practice.controller;

import com.blaise.practice.model.DrillSession;
import com.blaise.practice.service.BizException;
import com.blaise.practice.service.DrillService;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

/**
 * 学生：专项练习（M6 扩展）。掌握度页 → 说明页（/new，能练几道）→ 开始（/start，抽题放进 Session）→
 * 一题一题做（/student/drill，提交后跳到 ?result=记录 id，上面是批改结果、下面接着下一题）→ 本轮小结。
 */
@WebServlet(urlPatterns = {"/student/drill", "/student/drill/new", "/student/drill/start"})
public class DrillServlet extends HttpServlet {

    static final String PATH = "/student/drill";
    static final String SESSION_DRILL = "drill";

    private final DrillService service = new DrillService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        long studentId = WebUtil.currentUser(req).getId();
        try {
            switch (req.getServletPath()) {
                case "/student/drill/new" -> {
                    req.setAttribute("preview", service.preview(studentId,
                            WebUtil.requireLong(req, "courseId"), WebUtil.requireLong(req, "kpId")));
                    WebUtil.forward(req, resp, "student/drill-new");
                }
                case PATH -> show(req, resp, studentId);
                default -> throw new BizException(405, "请求方式不对");
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        long studentId = WebUtil.currentUser(req).getId();
        try {
            switch (req.getServletPath()) {
                case "/student/drill/start" -> start(req, resp, studentId);
                case PATH -> answer(req, resp, studentId);
                default -> doGet(req, resp);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private void start(HttpServletRequest req, HttpServletResponse resp, long studentId) throws SQLException, IOException {
        long courseId = WebUtil.requireLong(req, "courseId");
        long kpId = WebUtil.requireLong(req, "kpId");
        try {
            DrillSession drill = service.start(studentId, courseId, kpId);
            req.getSession().setAttribute(SESSION_DRILL, drill);
            WebUtil.redirect(req, resp, PATH);
        } catch (BizException e) {
            if (e.getHttpStatus() != 400) {
                throw e;
            }
            WebUtil.flash(req, "error", e.getMessage());
            WebUtil.redirect(req, resp, "/student/mastery?courseId=" + courseId);
        }
    }

    /** 当前这道题；有 result 参数时先显示上一题的批改结果。做完了显示本轮小结。 */
    private void show(HttpServletRequest req, HttpServletResponse resp, long studentId)
            throws SQLException, ServletException, IOException {
        DrillSession drill = drill(req);
        if (drill == null) {
            WebUtil.flash(req, "info", "在掌握度页选一个知识点，点“专项练习”开始");
            WebUtil.redirect(req, resp, "/student/mastery");
            return;
        }
        Long resultId = WebUtil.paramLong(req, "result");
        if (resultId != null) {
            req.setAttribute("result", service.result(resultId, studentId));
        }
        DrillService.Current current = service.current(drill);
        req.setAttribute("drill", drill);
        req.setAttribute("current", current);
        if (current == null) {
            req.setAttribute("summary", service.summary(drill));
        }
        WebUtil.forward(req, resp, "student/drill");
    }

    /** 提交一题。没作答、已经提交过这类情况回到练习页给一句提示；成功后跳到 ?result=记录 id，刷新不会重复提交。 */
    private void answer(HttpServletRequest req, HttpServletResponse resp, long studentId) throws SQLException, IOException {
        DrillSession drill = drill(req);
        if (drill == null) {
            WebUtil.flash(req, "info", "这一轮专项练习已经结束了");
            WebUtil.redirect(req, resp, "/student/mastery");
            return;
        }
        long questionId = WebUtil.requireLong(req, "questionId");
        String[] raw = req.getParameterValues("answer");
        List<String> values = raw == null ? List.of() : Arrays.asList(raw);
        boolean giveUp = req.getParameter("giveup") != null;
        try {
            long recordId = service.answer(drill, studentId, questionId, values, giveUp);
            WebUtil.redirect(req, resp, PATH + "?result=" + recordId);
        } catch (BizException e) {
            if (e.getHttpStatus() != 400 && e.getHttpStatus() != 409) {
                throw e;
            }
            WebUtil.flash(req, e.getHttpStatus() == 409 ? "info" : "error", e.getMessage());
            WebUtil.redirect(req, resp, PATH);
        }
    }

    private static DrillSession drill(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        return session == null ? null : (DrillSession) session.getAttribute(SESSION_DRILL);
    }
}
