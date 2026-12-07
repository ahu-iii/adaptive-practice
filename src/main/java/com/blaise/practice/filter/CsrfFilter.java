package com.blaise.practice.filter;

import com.blaise.practice.service.BizException;
import com.blaise.practice.util.Csrf;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * CSRF 防护：所有写请求（GET / HEAD / OPTIONS 以外）必须带上会话里的令牌，
 * 表单放在隐藏域 _csrf（&lt;ui:csrf/&gt;），AJAX 放在请求头 X-CSRF-Token（app.js 的 api()）。
 * 排在 AuthFilter 后面：没登录的写请求先被 AuthFilter 送去登录页，这里只需要处理登录表单和已登录用户。
 */
public class CsrfFilter extends HttpFilter {

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        String path = WebUtil.pathOf(req);
        if (AuthFilter.isStatic(path)) {
            chain.doFilter(req, resp);
            return;
        }
        // 页面渲染前保证会话里有令牌（登录页也要，所以这里会给未登录的访问者建会话）
        HttpSession session = req.getSession(true);
        String expected = Csrf.ensure(session);
        if (Csrf.needsCheck(req.getMethod()) && !Csrf.matches(expected, submitted(req))) {
            if ("/login".equals(path) && WebUtil.currentUser(req) == null) {
                // 登录页开着超过会话有效期再提交：令牌已经换了，留在登录页再来一次，不甩错误页
                req.setAttribute("error", "页面停留太久了，请再登录一次");
                req.setAttribute("username", req.getParameter("username"));
                WebUtil.forward(req, resp, "login");
                return;
            }
            throw BizException.forbidden("页面已过期，请刷新后再试");
        }
        chain.doFilter(req, resp);
    }

    /** 先看请求头，没有再看表单字段（JSON 请求体不会被 getParameter 读走）。 */
    private static String submitted(HttpServletRequest req) {
        String header = req.getHeader(Csrf.HEADER);
        if (header != null) {
            return header;
        }
        String type = req.getContentType();
        if (type != null && type.toLowerCase(java.util.Locale.ROOT).startsWith("multipart/")) {
            try {
                // Tomcat 的 getParameter 会吞掉解析上传内容时的错误，这里先显式解析一次
                req.getParts();
            } catch (IllegalStateException e) {
                // 超过 @MultipartConfig 的大小限制，表单字段读不出来
                throw new BizException("上传文件超过大小限制");
            } catch (IOException | ServletException e) {
                return null;
            }
        }
        return req.getParameter(Csrf.PARAM);
    }
}
