package com.blaise.practice.controller;

import com.blaise.practice.model.LoginUser;
import com.blaise.practice.model.Role;
import com.blaise.practice.service.AnswerService;
import com.blaise.practice.service.WrongBookService;
import com.blaise.practice.service.CourseService;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;

/** 根路径跳到当前角色的首页；各角色首页先共用一个占位页，后续里程碑替换成真实功能入口。 */
@WebServlet(urlPatterns = {"", "/admin/home", "/teacher/home", "/student/home"})
public class HomeServlet extends HttpServlet {

    private final CourseService courseService = new CourseService();
    private final AnswerService answerService = new AnswerService();
    private final WrongBookService wrongBookService = new WrongBookService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        LoginUser user = WebUtil.currentUser(req);
        if ("".equals(req.getServletPath()) || "/".equals(req.getServletPath())) {
            resp.sendRedirect(req.getContextPath() + user.getRole().homePath());
            return;
        }
        try {
            if (user.getRole() == Role.TEACHER) {
                req.setAttribute("courses", courseService.listByTeacher(user.getId()));
            } else if (user.getRole() == Role.STUDENT) {
                req.setAttribute("openPractices", answerService.openPractices(user.getId()));
                req.setAttribute("reviewDue", wrongBookService.dueCount(user.getId()));
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        WebUtil.forward(req, resp, "home");
    }
}
