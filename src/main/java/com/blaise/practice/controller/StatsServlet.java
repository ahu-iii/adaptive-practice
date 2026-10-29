package com.blaise.practice.controller;

import com.blaise.practice.model.Course;
import com.blaise.practice.service.BizException;
import com.blaise.practice.service.CourseService;
import com.blaise.practice.service.StatsService;
import com.blaise.practice.service.StatsService.CourseStats;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** 教师：统计与导出（spec §9）。默认看第一门任教课程；导出的是当前课程。 */
@WebServlet(urlPatterns = {"/teacher/stats", "/teacher/stats/export"})
public class StatsServlet extends HttpServlet {

    private final CourseService courseService = new CourseService();
    private final StatsService statsService = new StatsService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        long teacherId = WebUtil.currentUser(req).getId();
        try {
            switch (req.getServletPath()) {
                case "/teacher/stats" -> page(req, resp, teacherId);
                case "/teacher/stats/export" -> export(req, resp, teacherId);
                default -> throw new BizException(405, "请求方式不对");
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private void page(HttpServletRequest req, HttpServletResponse resp, long teacherId)
            throws SQLException, ServletException, IOException {
        List<Course> courses = courseService.listByTeacher(teacherId);
        Long courseId = WebUtil.paramLong(req, "courseId");
        if (courseId == null && !courses.isEmpty()) {
            courseId = courses.get(0).getId();
        }
        req.setAttribute("courses", courses);
        req.setAttribute("courseId", courseId);
        if (courseId != null) {
            req.setAttribute("stats", statsService.course(courseId, teacherId, false));
        }
        WebUtil.forward(req, resp, "teacher/stats");
    }

    private void export(HttpServletRequest req, HttpServletResponse resp, long teacherId) throws SQLException, IOException {
        long courseId = WebUtil.requireLong(req, "courseId");
        CourseStats stats = statsService.course(courseId, teacherId, true);
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        // 课程名里可能有文件名不允许的字符
        String name = stats.getCourse().getName().replaceAll("[\\\\/:*?\"<>|]", "_");
        resp.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        WebUtil.attachment(resp, name + "-统计-" + day + ".xlsx", "stats-" + courseId + "-" + day + ".xlsx");
        statsService.writeExcel(stats, resp.getOutputStream());
    }
}
