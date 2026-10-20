package com.blaise.practice.controller;

import com.blaise.practice.model.Course;
import com.blaise.practice.service.BizException;
import com.blaise.practice.service.CourseService;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** 管理员：课程管理与任课分配、选课学生。 */
@WebServlet(urlPatterns = {"/admin/courses", "/admin/courses/edit", "/admin/courses/save", "/admin/courses/delete"})
public class AdminCourseServlet extends HttpServlet {

    private final CourseService courseService = new CourseService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            switch (req.getServletPath()) {
                case "/admin/courses/edit" -> {
                    Long id = WebUtil.paramLong(req, "id");
                    Course course = id == null ? new Course() : courseService.require(id);
                    List<Long> studentIds = id == null ? List.of() : courseService.studentIds(id);
                    showForm(req, resp, course, studentIds, null);
                }
                case "/admin/courses" -> {
                    req.setAttribute("courses", courseService.listAll());
                    WebUtil.forward(req, resp, "admin/courses");
                }
                default -> throw new BizException(405, "请求方式不对");
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            switch (req.getServletPath()) {
                case "/admin/courses/save" -> save(req, resp);
                case "/admin/courses/delete" -> delete(req, resp);
                default -> doGet(req, resp);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private void save(HttpServletRequest req, HttpServletResponse resp)
            throws SQLException, ServletException, IOException {
        Course course = new Course();
        course.setId(WebUtil.paramLong(req, "id"));
        course.setName(req.getParameter("name"));
        course.setDescription(req.getParameter("description"));
        course.setTeacherId(WebUtil.paramLong(req, "teacherId"));
        List<Long> studentIds = new ArrayList<>();
        String[] values = req.getParameterValues("studentId");
        if (values != null) {
            for (String v : values) {
                try {
                    studentIds.add(Long.parseLong(v));
                } catch (NumberFormatException e) {
                    throw new BizException("参数 studentId 格式不对");
                }
            }
        }
        try {
            boolean isNew = course.getId() == null;
            courseService.save(course, studentIds);
            WebUtil.flash(req, "success", (isNew ? "已创建课程“" : "已保存课程“") + course.getName()
                    + "”，选课学生 " + studentIds.size() + " 人");
            WebUtil.redirect(req, resp, "/admin/courses");
        } catch (BizException e) {
            if (e.getHttpStatus() != 400) {
                throw e;
            }
            showForm(req, resp, course, studentIds, e.getMessage());
        }
    }

    private void delete(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        long id = WebUtil.requireLong(req, "id");
        try {
            Course course = courseService.require(id);
            courseService.delete(id);
            WebUtil.flash(req, "success", "已删除课程“" + course.getName() + "”");
        } catch (BizException e) {
            if (e.getHttpStatus() != 400) {
                throw e;
            }
            WebUtil.flash(req, "error", e.getMessage());
        }
        WebUtil.redirect(req, resp, "/admin/courses");
    }

    private void showForm(HttpServletRequest req, HttpServletResponse resp, Course course, List<Long> studentIds,
                          String error) throws SQLException, ServletException, IOException {
        req.setAttribute("course", course);
        req.setAttribute("studentIds", studentIds);
        req.setAttribute("teachers", courseService.teacherOptions());
        req.setAttribute("students", courseService.studentOptions());
        req.setAttribute("error", error);
        WebUtil.forward(req, resp, "admin/course-form");
    }
}
