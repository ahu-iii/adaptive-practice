package com.blaise.practice.filter;

import com.blaise.practice.model.LoginUser;
import com.blaise.practice.service.UserService;
import com.blaise.practice.util.JsonUtil;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** 第一层权限（URL 级）：未登录只能访问登录页和静态资源；还在用初始密码的只能去改密码。 */
public class AuthFilter extends HttpFilter {

    public static final String PASSWORD_PATH = "/account/password";

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        LoginUser user = WebUtil.currentUser(req);
        // 管理员刚停用的账号：当前会话立即失效，不用等它自己退出
        if (user != null && UserService.isRevoked(user.getId())) {
            req.getSession().invalidate();
            user = null;
        }
        String path = WebUtil.pathOf(req);
        // 还在用初始密码：除了改密码页和退出，哪里都去不了
        if (user != null && user.isMustChangePassword() && !allowedBeforePasswordChange(path)) {
            if (WebUtil.isAjax(req)) {
                JsonUtil.write(resp, HttpServletResponse.SC_FORBIDDEN,
                        JsonUtil.Result.fail(403, "请先修改初始密码"));
            } else {
                resp.sendRedirect(req.getContextPath() + PASSWORD_PATH);
            }
            return;
        }
        if (isPublic(path) || user != null) {
            chain.doFilter(req, resp);
            return;
        }
        if (WebUtil.isAjax(req)) {
            JsonUtil.write(resp, HttpServletResponse.SC_UNAUTHORIZED,
                    JsonUtil.Result.fail(401, "登录已过期，请重新登录"));
        } else {
            resp.sendRedirect(req.getContextPath() + "/login");
        }
    }

    static boolean isPublic(String path) {
        return path.equals("/login") || isStatic(path);
    }

    static boolean isStatic(String path) {
        return path.startsWith("/static/") || path.equals("/favicon.ico");
    }

    /** 必须先改密码的用户能访问的路径。 */
    static boolean allowedBeforePasswordChange(String path) {
        return path.equals(PASSWORD_PATH) || path.equals("/logout") || isStatic(path);
    }
}
