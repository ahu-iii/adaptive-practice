package com.blaise.wrongbook.filter;

import com.blaise.wrongbook.model.LoginUser;
import com.blaise.wrongbook.model.Role;
import com.blaise.wrongbook.service.BizException;
import com.blaise.wrongbook.util.WebUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * 第一层权限（URL 级）：/admin/*、/teacher/*、/student/* 只允许对应角色访问。
 * 第二层（数据归属）不在这里做，而是在 Service/DAO 里用 Session 中的用户 id 校验。
 */
public class RoleFilter extends HttpFilter {

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        Role required = Role.requiredFor(WebUtil.pathOf(req));
        LoginUser user = WebUtil.currentUser(req);
        if (required != null && (user == null || user.getRole() != required)) {
            throw BizException.forbidden("无权访问该页面");
        }
        chain.doFilter(req, resp);
    }
}
