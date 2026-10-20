package com.blaise.practice.controller;

import com.blaise.practice.service.CourseService;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;

/** 教师：我任教的课程（课程本身由管理员维护）。 */
@WebServlet("/teacher/courses")
public class CourseServlet extends HttpServlet {

    private final CourseService courseService = new CourseService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            req.setAttribute("courses", courseService.listByTeacher(WebUtil.currentUser(req).getId()));
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        WebUtil.forward(req, resp, "teacher/courses");
    }
}
