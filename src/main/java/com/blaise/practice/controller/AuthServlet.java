package com.blaise.practice.controller;

import com.blaise.practice.model.LoginUser;
import com.blaise.practice.service.BizException;
import com.blaise.practice.service.UserService;
import com.blaise.practice.util.Csrf;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;

@WebServlet(urlPatterns = {"/login", "/logout"})
public class AuthServlet extends HttpServlet {

    private final UserService userService = new UserService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if ("/logout".equals(req.getServletPath())) {
            // 退出只收 POST（带 CSRF 令牌）：GET 能被别的网站用一张图片的地址触发
            throw new BizException(405, "请求方式不对");
        }
        LoginUser current = WebUtil.currentUser(req);
        if (current != null) {
            resp.sendRedirect(req.getContextPath() + current.getRole().homePath());
            return;
        }
        WebUtil.forward(req, resp, "login");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if ("/logout".equals(req.getServletPath())) {
            HttpSession session = req.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        String username = req.getParameter("username");
        try {
            LoginUser user = userService.login(username, req.getParameter("password"));
            HttpSession session = req.getSession(true);
            session.setAttribute(WebUtil.SESSION_USER, user);
            // 登录成功后换 Session ID，防会话固定攻击
            req.changeSessionId();
            Csrf.rotate(session);
            // 还在用初始密码的，AuthFilter 会把首页请求转到改密码页
            resp.sendRedirect(req.getContextPath() + user.getRole().homePath());
        } catch (BizException e) {
            req.setAttribute("error", e.getMessage());
            req.setAttribute("username", username);
            WebUtil.forward(req, resp, "login");
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }
}
