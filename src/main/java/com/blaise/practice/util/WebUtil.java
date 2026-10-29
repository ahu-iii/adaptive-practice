package com.blaise.practice.util;

import com.blaise.practice.model.LoginUser;
import com.blaise.practice.service.BizException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Servlet / Filter 共用的小工具。 */
public final class WebUtil {

    public static final String SESSION_USER = "loginUser";
    public static final String SESSION_FLASH = "flash";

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

    /** 重定向到应用内路径，例如 /teacher/questions?courseId=1。 */
    public static void redirect(HttpServletRequest req, HttpServletResponse resp, String path) throws IOException {
        resp.sendRedirect(req.getContextPath() + path);
    }

    /** 下一个页面显示一次的提示，配合重定向使用。 */
    public static void flash(HttpServletRequest req, String type, String message) {
        req.getSession().setAttribute(SESSION_FLASH, new Flash(type, message));
    }

    /** 去掉首尾空白，空串当作 null。 */
    public static String param(HttpServletRequest req, String name) {
        String value = req.getParameter(name);
        if (value == null) {
            return null;
        }
        value = value.trim();
        return value.isEmpty() ? null : value;
    }

    /** 没传或为空返回 null；不是数字说明参数被改过，按请求错误处理。 */
    public static Long paramLong(HttpServletRequest req, String name) {
        String value = param(req, name);
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new BizException("参数 " + name + " 格式不对");
        }
    }

    public static long requireLong(HttpServletRequest req, String name) {
        Long value = paramLong(req, name);
        if (value == null) {
            throw new BizException("缺少参数 " + name);
        }
        return value;
    }

    public static Integer paramInt(HttpServletRequest req, String name) {
        Long value = paramLong(req, name);
        if (value == null) {
            return null;
        }
        if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new BizException("参数 " + name + " 格式不对");
        }
        return value.intValue();
    }

    /** 枚举参数；值不在枚举里时当作没传（筛选条件被改坏不至于报错）。 */
    public static <E extends Enum<E>> E paramEnum(HttpServletRequest req, String name, Class<E> type) {
        String value = param(req, name);
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** 下载文件名：中文名用 RFC 5987 的 filename*，老浏览器退回 ASCII 名。 */
    public static void attachment(HttpServletResponse resp, String fileName, String asciiFallback) {
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        resp.setHeader("Content-Disposition",
                "attachment; filename=\"" + asciiFallback + "\"; filename*=UTF-8''" + encoded);
    }

    /** 写操作只接受 POST，防止通过链接或图片地址触发删除。 */
    public static void requirePost(HttpServletRequest req) {
        if (!"POST".equals(req.getMethod())) {
            throw new BizException(405, "请求方式不对");
        }
    }
}
