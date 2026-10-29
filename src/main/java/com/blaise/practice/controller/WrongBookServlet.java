package com.blaise.practice.controller;

import com.blaise.practice.model.Course;
import com.blaise.practice.model.ErrorType;
import com.blaise.practice.model.KpMastery;
import com.blaise.practice.model.WrongItemStatus;
import com.blaise.practice.service.BizException;
import com.blaise.practice.service.DrillService;
import com.blaise.practice.service.WrongAnalysisService;
import com.blaise.practice.service.WrongBookService;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 学生：错题本、“我已掌握”、AI 错因分析（M5）、今日复习（作答 + 结果）、知识点掌握度（M4，每行带专项练习入口，M6）。
 */
@WebServlet(urlPatterns = {"/student/wrongbook", "/student/wrongbook/master", "/student/wrongbook/analyze",
        "/student/review", "/student/mastery"})
public class WrongBookServlet extends HttpServlet {

    static final String LIST_PATH = "/student/wrongbook";
    static final String REVIEW_PATH = "/student/review";

    /** “我已掌握”之后回到原来的筛选和页码；只接受普通查询参数，不让它变成任意跳转。 */
    private static final Pattern SAFE_QUERY = Pattern.compile("[A-Za-z0-9_=&%.-]*");

    private final WrongBookService service = new WrongBookService();
    private final WrongAnalysisService analysisService = new WrongAnalysisService();
    private final DrillService drillService = new DrillService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        long studentId = WebUtil.currentUser(req).getId();
        try {
            switch (req.getServletPath()) {
                case LIST_PATH -> list(req, resp, studentId);
                case REVIEW_PATH -> review(req, resp, studentId);
                case "/student/mastery" -> mastery(req, resp, studentId);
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
                case "/student/wrongbook/master" -> master(req, resp, studentId);
                case "/student/wrongbook/analyze" -> analyze(req, resp);
                case REVIEW_PATH -> answer(req, resp, studentId);
                default -> doGet(req, resp);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    /** “我已掌握”，完成后回到原来的筛选和页码，并定位到这道题。 */
    private void master(HttpServletRequest req, HttpServletResponse resp, long studentId) throws SQLException, IOException {
        long id = WebUtil.requireLong(req, "id");
        try {
            service.markMastered(id, studentId);
            WebUtil.flash(req, "success", "已标记为已掌握，这道题不再安排复习");
        } catch (BizException e) {
            if (e.getHttpStatus() != 400) {
                throw e;
            }
            WebUtil.flash(req, "error", e.getMessage());
        }
        WebUtil.redirect(req, resp, LIST_PATH + backQuery(req) + "#w-" + id);
    }

    /** 点“分析错因”：排队后回到原来的位置；额度用完（429）这类提示留在页面上。 */
    private void analyze(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        long id = WebUtil.requireLong(req, "id");
        try {
            analysisService.request(id, WebUtil.currentUser(req));
            WebUtil.flash(req, "success", "AI 正在分析这道题的错因，过几秒刷新页面查看");
        } catch (BizException e) {
            if (e.getHttpStatus() != 400 && e.getHttpStatus() != 429) {
                throw e;
            }
            WebUtil.flash(req, "error", e.getMessage());
        }
        WebUtil.redirect(req, resp, LIST_PATH + backQuery(req) + "#w-" + id);
    }

    /** 回到原来的筛选和页码；只接受普通查询参数，不让它变成任意跳转。 */
    private static String backQuery(HttpServletRequest req) {
        String back = WebUtil.param(req, "back");
        return back != null && SAFE_QUERY.matcher(back).matches() ? "?" + back : "";
    }

    private void list(HttpServletRequest req, HttpServletResponse resp, long studentId)
            throws SQLException, ServletException, IOException {
        Long courseId = WebUtil.paramLong(req, "courseId");
        Long kpId = courseId == null ? null : WebUtil.paramLong(req, "kpId");
        WrongItemStatus status = WebUtil.paramEnum(req, "status", WrongItemStatus.class);
        ErrorType errorType = WebUtil.paramEnum(req, "errorType", ErrorType.class);
        Integer page = WebUtil.paramInt(req, "page");
        req.setAttribute("courses", service.courses(studentId));
        req.setAttribute("kps", service.knowledgePoints(studentId, courseId));
        req.setAttribute("page", service.list(studentId, courseId, kpId, status, errorType, page == null ? 1 : page));
        req.setAttribute("courseId", courseId);
        req.setAttribute("kpId", kpId);
        req.setAttribute("status", status);
        req.setAttribute("statuses", WrongItemStatus.values());
        req.setAttribute("errorType", errorType);
        req.setAttribute("errorTypes", ErrorType.values());
        req.setAttribute("query", req.getQueryString() == null ? "" : req.getQueryString());
        WebUtil.forward(req, resp, "student/wrongbook");
    }

    /** 今日复习：有 result 参数时先显示上一题的结果，下面接着下一题。 */
    private void review(HttpServletRequest req, HttpServletResponse resp, long studentId)
            throws SQLException, ServletException, IOException {
        Long resultId = WebUtil.paramLong(req, "result");
        if (resultId != null) {
            req.setAttribute("result", service.result(resultId, studentId));
        }
        req.setAttribute("queue", service.queue(studentId));
        WebUtil.forward(req, resp, "student/review");
    }

    /**
     * 提交一次复习。没作答、已经复习过这类情况回到复习页给一句提示；成功后跳到 ?result=复习记录 id，
     * 刷新结果页不会重复提交。
     */
    private void answer(HttpServletRequest req, HttpServletResponse resp, long studentId) throws IOException {
        long id = WebUtil.requireLong(req, "id");
        String[] raw = req.getParameterValues("answer");
        List<String> values = raw == null ? List.of() : Arrays.asList(raw);
        boolean giveUp = req.getParameter("giveup") != null;
        String check = req.getParameter("selfcheck");
        Boolean selfCheck = "right".equals(check) ? Boolean.TRUE : "wrong".equals(check) ? Boolean.FALSE : null;
        try {
            long logId = service.review(id, studentId, values, giveUp, selfCheck);
            WebUtil.redirect(req, resp, REVIEW_PATH + "?result=" + logId);
        } catch (BizException e) {
            if (e.getHttpStatus() != 400 && e.getHttpStatus() != 409) {
                throw e;
            }
            WebUtil.flash(req, e.getHttpStatus() == 409 ? "info" : "error", e.getMessage());
            WebUtil.redirect(req, resp, REVIEW_PATH);
        }
    }

    /** 掌握度：默认看第一门课。 */
    private void mastery(HttpServletRequest req, HttpServletResponse resp, long studentId)
            throws SQLException, ServletException, IOException {
        List<Course> courses = service.courses(studentId);
        Long courseId = WebUtil.paramLong(req, "courseId");
        if (courseId == null && !courses.isEmpty()) {
            courseId = courses.get(0).getId();
        }
        req.setAttribute("courses", courses);
        req.setAttribute("courseId", courseId);
        if (courseId != null) {
            WrongBookService.MasteryView view = service.mastery(studentId, courseId);
            req.setAttribute("rows", view.getRows());
            req.setAttribute("total", view.getTotal());
            req.setAttribute("drillSize", DrillService.SIZE);
            req.setAttribute("drillable", drillService.availableByKp(courseId,
                    view.getRows().stream().map(KpMastery::getKp).toList()));
        }
        WebUtil.forward(req, resp, "student/mastery");
    }
}
