package com.blaise.wrongbook.filter;

import com.blaise.wrongbook.util.JsonUtil;
import com.blaise.wrongbook.util.WebUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** 第一层权限（URL 级）：未登录只能访问登录页和静态资源。 */
public class AuthFilter extends HttpFilter {

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        if (isPublic(WebUtil.pathOf(req)) || WebUtil.currentUser(req) != null) {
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
        return path.equals("/login") || path.startsWith("/static/") || path.equals("/favicon.ico");
    }
}
