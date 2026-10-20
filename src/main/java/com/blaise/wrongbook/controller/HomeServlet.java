package com.blaise.wrongbook.controller;

import com.blaise.wrongbook.model.LoginUser;
import com.blaise.wrongbook.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** 根路径跳到当前角色的首页；各角色首页先共用一个占位页，后续里程碑替换成真实功能入口。 */
@WebServlet(urlPatterns = {"", "/admin/home", "/teacher/home", "/student/home"})
public class HomeServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        LoginUser user = WebUtil.currentUser(req);
        if ("".equals(req.getServletPath()) || "/".equals(req.getServletPath())) {
            resp.sendRedirect(req.getContextPath() + user.getRole().homePath());
            return;
        }
        WebUtil.forward(req, resp, "home");
    }
}
