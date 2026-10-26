package com.blaise.practice.controller;

import com.blaise.practice.service.AnswerService;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;

/** 学生：我的课程（自己选的课，带练习数）。 */
@WebServlet("/student/courses")
public class StudentCourseServlet extends HttpServlet {

    private final AnswerService answerService = new AnswerService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            req.setAttribute("courses", answerService.courses(WebUtil.currentUser(req).getId()));
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        WebUtil.forward(req, resp, "student/courses");
    }
}
