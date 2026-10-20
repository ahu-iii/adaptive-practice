package com.blaise.wrongbook.filter;

import com.blaise.wrongbook.service.BizException;
import com.blaise.wrongbook.util.JsonUtil;
import com.blaise.wrongbook.util.WebUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 全局异常处理：
 * BizException → 友好提示（AJAX 返回 JSON，页面请求转发到错误页）；
 * 其他异常 → 记日志，返回 500，不把堆栈暴露给用户。
 */
public class ExceptionFilter extends HttpFilter {

    private static final Logger LOG = Logger.getLogger(ExceptionFilter.class.getName());

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        try {
            chain.doFilter(req, resp);
        } catch (Exception e) {
            Throwable cause = unwrap(e);
            if (cause instanceof BizException biz) {
                render(req, resp, biz.getHttpStatus(), biz.getMessage());
            } else {
                LOG.log(Level.SEVERE, "未处理异常: " + req.getMethod() + " " + req.getRequestURI(), cause);
                render(req, resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "服务器开小差了，请稍后再试");
            }
        }
    }

    private static Throwable unwrap(Throwable e) {
        Throwable t = e;
        while (t instanceof ServletException && t.getCause() != null) {
            t = t.getCause();
        }
        return t;
    }

    private static void render(HttpServletRequest req, HttpServletResponse resp, int status, String msg)
            throws IOException, ServletException {
        if (resp.isCommitted()) {
            return;
        }
        resp.reset();
        if (WebUtil.isAjax(req)) {
            JsonUtil.write(resp, status, JsonUtil.Result.fail(status, msg));
            return;
        }
        resp.setStatus(status);
        req.setAttribute("errorStatus", status);
        req.setAttribute("errorMessage", msg);
        WebUtil.forward(req, resp, "common/error");
    }
}
