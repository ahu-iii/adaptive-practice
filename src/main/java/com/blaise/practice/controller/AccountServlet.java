package com.blaise.practice.controller;

import com.blaise.practice.filter.AuthFilter;
import com.blaise.practice.model.LoginUser;
import com.blaise.practice.service.BizException;
import com.blaise.practice.service.PasswordRules;
import com.blaise.practice.service.UserService;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;

/**
 * 修改自己的密码，三种角色共用。还在用初始密码的账号登录后会被 AuthFilter 送到这里，改完才能去别的页面。
 * 改的是谁只看 Session 里的当前用户，表单里没有用户 id。
 */
@WebServlet(AuthFilter.PASSWORD_PATH)
public class AccountServlet extends HttpServlet {

    private final UserService userService = new UserService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        show(req, resp, null);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        LoginUser user = WebUtil.currentUser(req);
        try {
            userService.changePassword(user.getId(), req.getParameter("current"), req.getParameter("next"),
                    req.getParameter("confirm"));
        } catch (BizException e) {
            if (e.getHttpStatus() != 400) {
                throw e;
            }
            show(req, resp, e.getMessage());
            return;
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        req.getSession().setAttribute(WebUtil.SESSION_USER, user.passwordChanged());
        WebUtil.flash(req, "success", "密码已修改，下次请使用新密码登录");
        WebUtil.redirect(req, resp, user.getRole().homePath());
    }

    private void show(HttpServletRequest req, HttpServletResponse resp, String error) throws ServletException, IOException {
        req.setAttribute("error", error);
        req.setAttribute("minLength", PasswordRules.MIN_LENGTH);
        req.setAttribute("maxLength", PasswordRules.MAX_LENGTH);
        WebUtil.forward(req, resp, "account/password");
    }
}
