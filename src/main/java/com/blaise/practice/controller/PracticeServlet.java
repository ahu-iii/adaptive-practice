package com.blaise.practice.controller;

import com.blaise.practice.model.Course;
import com.blaise.practice.model.Practice;
import com.blaise.practice.model.PracticeStatus;
import com.blaise.practice.service.BizException;
import com.blaise.practice.service.CourseService;
import com.blaise.practice.service.PracticeService;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 教师：练习列表、新建草稿、练习详情（草稿可编辑试卷，已发布只读）、改基本信息、发布、撤回、删除草稿。
 * 组卷（挑题、随机抽题、改分值、调顺序）在 {@link PracticePaperServlet}。
 */
@WebServlet(urlPatterns = {"/teacher/practices", "/teacher/practices/new", "/teacher/practices/create",
        "/teacher/practices/edit", "/teacher/practices/info", "/teacher/practices/publish",
        "/teacher/practices/withdraw", "/teacher/practices/delete"})
public class PracticeServlet extends HttpServlet {

    static final String LIST_PATH = "/teacher/practices";

    private final PracticeService practiceService = new PracticeService();
    private final CourseService courseService = new CourseService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        long teacherId = WebUtil.currentUser(req).getId();
        try {
            switch (req.getServletPath()) {
                case LIST_PATH -> list(req, resp, teacherId);
                case "/teacher/practices/new" -> {
                    Practice p = new Practice();
                    p.setCourseId(WebUtil.paramLong(req, "courseId"));
                    // 默认：下一个整点开始，一周后截止
                    LocalDateTime start = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1);
                    p.setStartAt(start);
                    p.setEndAt(start.plusDays(7));
                    showNewForm(req, resp, p, null, teacherId);
                }
                case "/teacher/practices/edit" -> {
                    Practice p = practiceService.require(WebUtil.requireLong(req, "id"), teacherId);
                    showDetail(req, resp, p, null);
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
                case "/teacher/practices/create" -> create(req, resp, teacherId);
                case "/teacher/practices/info" -> saveInfo(req, resp, teacherId);
                case "/teacher/practices/publish" -> {
                    long id = WebUtil.requireLong(req, "id");
                    act(req, () -> practiceService.publish(id, teacherId), "已发布，选课学生现在可以看到这次练习");
                    WebUtil.redirect(req, resp, PracticePaperServlet.editPath(id));
                }
                case "/teacher/practices/withdraw" -> {
                    long id = WebUtil.requireLong(req, "id");
                    act(req, () -> practiceService.withdraw(id, teacherId), "已撤回为草稿，学生暂时看不到这次练习");
                    WebUtil.redirect(req, resp, PracticePaperServlet.editPath(id));
                }
                case "/teacher/practices/delete" -> {
                    long id = WebUtil.requireLong(req, "id");
                    if (act(req, () -> practiceService.delete(id, teacherId), "已删除草稿")) {
                        WebUtil.redirect(req, resp, LIST_PATH);
                    } else {
                        WebUtil.redirect(req, resp, PracticePaperServlet.editPath(id));
                    }
                }
                default -> doGet(req, resp);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private void list(HttpServletRequest req, HttpServletResponse resp, long teacherId)
            throws SQLException, ServletException, IOException {
        Long courseId = WebUtil.paramLong(req, "courseId");
        PracticeStatus status = WebUtil.paramEnum(req, "status", PracticeStatus.class);
        req.setAttribute("courses", courseService.listByTeacher(teacherId));
        req.setAttribute("practices", practiceService.list(teacherId, courseId, status));
        req.setAttribute("courseId", courseId);
        req.setAttribute("status", status);
        req.setAttribute("statuses", PracticeStatus.values());
        WebUtil.forward(req, resp, "teacher/practices");
    }

    private void create(HttpServletRequest req, HttpServletResponse resp, long teacherId)
            throws SQLException, ServletException, IOException {
        Practice p = fromForm(req);
        p.setCourseId(WebUtil.paramLong(req, "courseId"));
        long id;
        try {
            id = practiceService.create(p, teacherId);
        } catch (BizException e) {
            if (e.getHttpStatus() != 400) {
                throw e;
            }
            showNewForm(req, resp, p, e.getMessage(), teacherId);
            return;
        }
        WebUtil.flash(req, "success", "已创建草稿，接下来往试卷里加题");
        WebUtil.redirect(req, resp, PracticePaperServlet.editPath(id));
    }

    private void saveInfo(HttpServletRequest req, HttpServletResponse resp, long teacherId)
            throws SQLException, ServletException, IOException {
        long id = WebUtil.requireLong(req, "id");
        Practice submitted = fromForm(req);
        submitted.setId(id);
        try {
            practiceService.updateInfo(submitted, teacherId);
        } catch (BizException e) {
            if (e.getHttpStatus() != 400) {
                throw e;
            }
            // 出错时原样回显刚填的内容，其余信息以库里为准
            Practice p = practiceService.require(id, teacherId);
            if (p.isDraft()) {
                p.setTitle(submitted.getTitle());
                p.setStartAt(submitted.getStartAt());
                p.setEndAt(submitted.getEndAt());
            }
            showDetail(req, resp, p, e.getMessage());
            return;
        }
        WebUtil.flash(req, "success", "已保存基本信息");
        WebUtil.redirect(req, resp, PracticePaperServlet.editPath(id));
    }

    private void showNewForm(HttpServletRequest req, HttpServletResponse resp, Practice p, String error, long teacherId)
            throws SQLException, ServletException, IOException {
        List<Course> courses = courseService.listByTeacher(teacherId);
        if (p.getCourseId() == null && !courses.isEmpty()) {
            p.setCourseId(courses.get(0).getId());
        }
        req.setAttribute("p", p);
        req.setAttribute("courses", courses);
        req.setAttribute("error", error);
        WebUtil.forward(req, resp, "teacher/practice-new");
    }

    private void showDetail(HttpServletRequest req, HttpServletResponse resp, Practice p, String infoError)
            throws SQLException, ServletException, IOException {
        req.setAttribute("p", p);
        req.setAttribute("rows", practiceService.questions(p.getId()));
        req.setAttribute("infoError", infoError);
        WebUtil.forward(req, resp, "teacher/practice-edit");
    }

    /** 标题和作答时间。datetime-local 提交的是 2026-10-26T14:00；格式不对当作没填，由校验给出提示。 */
    private static Practice fromForm(HttpServletRequest req) {
        Practice p = new Practice();
        p.setTitle(req.getParameter("title"));
        p.setStartAt(paramDateTime(req, "startAt"));
        p.setEndAt(paramDateTime(req, "endAt"));
        return p;
    }

    private static LocalDateTime paramDateTime(HttpServletRequest req, String name) {
        String value = WebUtil.param(req, name);
        if (value == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(value).truncatedTo(ChronoUnit.MINUTES);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** 执行一个写操作：成功留成功提示（successMessage 为 null 时不提示），业务错误留错误提示；返回是否成功。 */
    static boolean act(HttpServletRequest req, Runnable action, String successMessage) {
        try {
            action.run();
            if (successMessage != null) {
                WebUtil.flash(req, "success", successMessage);
            }
            return true;
        } catch (BizException e) {
            if (e.getHttpStatus() != 400) {
                throw e;
            }
            WebUtil.flash(req, "error", e.getMessage());
            return false;
        }
    }
}
