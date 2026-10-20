package com.blaise.wrongbook.util;

import com.blaise.wrongbook.model.LoginUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/** Servlet / Filter 共用的小工具。 */
public final class WebUtil {

    public static final String SESSION_USER = "loginUser";

    private WebUtil() {
    }

    /** AJAX 请求返回 JSON，页面请求跳页面。 */
    public static boolean isAjax(HttpServletRequest req) {
        String accept = req.getHeader("Accept");
        return "XMLHttpRequest".equals(req.getHeader("X-Requested-With"))
                || (accept != null && accept.contains("application/json"));
    }

    /** 当前用户只从 Session 取，不信任表单或 URL 中的任何 id。 */
    public static LoginUser currentUser(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        return session == null ? null : (LoginUser) session.getAttribute(SESSION_USER);
    }

    /** 去掉 context path 后的路径，例如 /teacher/questions。 */
    public static String pathOf(HttpServletRequest req) {
        return req.getRequestURI().substring(req.getContextPath().length());
    }

    /** 转发到 /WEB-INF/jsp/{jsp}.jsp，JSP 不能被浏览器直接访问。 */
    public static void forward(HttpServletRequest req, HttpServletResponse resp, String jsp)
            throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/jsp/" + jsp + ".jsp").forward(req, resp);
    }
}
