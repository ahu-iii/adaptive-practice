package com.blaise.practice.controller;

import com.blaise.practice.model.Role;
import com.blaise.practice.model.User;
import com.blaise.practice.model.UserStatus;
import com.blaise.practice.service.BizException;
import com.blaise.practice.service.UserService;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.regex.Pattern;

/** 管理员：用户管理（spec §2、§9）——列表筛选、新建账号、改姓名、停用 / 启用、重置密码。 */
@WebServlet(urlPatterns = {"/admin/users", "/admin/users/new", "/admin/users/create", "/admin/users/rename",
        "/admin/users/status", "/admin/users/reset"})
public class AdminUserServlet extends HttpServlet {

    static final String LIST_PATH = "/admin/users";

    /** 操作完回到原来的筛选和页码；只接受普通查询参数，不让它变成任意跳转。 */
    private static final Pattern SAFE_QUERY = Pattern.compile("[A-Za-z0-9_=&%.+-]*");

    private final UserService userService = new UserService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            switch (req.getServletPath()) {
                case LIST_PATH -> list(req, resp);
                case "/admin/users/new" -> showForm(req, resp, null, null, null, null);
                default -> throw new BizException(405, "请求方式不对");
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            switch (req.getServletPath()) {
                case "/admin/users/create" -> create(req, resp);
                case "/admin/users/rename" -> {
                    long id = WebUtil.requireLong(req, "id");
                    act(req, resp, id, () -> "已把姓名改为“" + userService.rename(id, req.getParameter("realName")).getRealName() + "”");
                }
                case "/admin/users/status" -> {
                    long id = WebUtil.requireLong(req, "id");
                    UserStatus status = WebUtil.paramEnum(req, "status", UserStatus.class);
                    long me = WebUtil.currentUser(req).getId();
                    act(req, resp, id, () -> {
                        User u = userService.setStatus(id, status, me);
                        return u.isActive() ? "已启用“" + u.getRealName() + "”，可以重新登录"
                                : "已停用“" + u.getRealName() + "”，这个账号不能再登录，已登录的会话也已失效";
                    });
                }
                case "/admin/users/reset" -> {
                    long id = WebUtil.requireLong(req, "id");
                    act(req, resp, id, () -> "已把“" + userService.resetPassword(id).getRealName() + "”的密码重置为初始密码 "
                            + UserService.DEFAULT_PASSWORD + "，下次登录要先改密码");
                }
                default -> doGet(req, resp);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private void list(HttpServletRequest req, HttpServletResponse resp) throws SQLException, ServletException, IOException {
        Role role = WebUtil.paramEnum(req, "role", Role.class);
        String keyword = WebUtil.param(req, "keyword");
        Integer page = WebUtil.paramInt(req, "page");
        req.setAttribute("page", userService.list(role, keyword, page == null ? 1 : page));
        req.setAttribute("role", role);
        req.setAttribute("roles", Role.values());
        req.setAttribute("keyword", keyword);
        req.setAttribute("query", req.getQueryString() == null ? "" : req.getQueryString());
        req.setAttribute("meId", WebUtil.currentUser(req).getId());
        req.setAttribute("defaultPassword", UserService.DEFAULT_PASSWORD);
        WebUtil.forward(req, resp, "admin/users");
    }

    private void create(HttpServletRequest req, HttpServletResponse resp) throws SQLException, ServletException, IOException {
        String username = req.getParameter("username");
        String realName = req.getParameter("realName");
        Role role = WebUtil.paramEnum(req, "role", Role.class);
        try {
            User u = userService.create(username, realName, role);
            WebUtil.flash(req, "success", "已创建" + u.getRoleLabel() + "账号 " + u.getUsername() + "（" + u.getRealName()
                    + "），初始密码 " + UserService.DEFAULT_PASSWORD + "，第一次登录要先改密码");
            WebUtil.redirect(req, resp, LIST_PATH + "?keyword=" + u.getUsername() + "#u-" + u.getId());
        } catch (BizException e) {
            if (e.getHttpStatus() != 400) {
                throw e;
            }
            showForm(req, resp, username, realName, role, e.getMessage());
        }
    }

    /** 行内操作：成功和 400 类错误都用提示条，回到原来的位置。 */
    private void act(HttpServletRequest req, HttpServletResponse resp, long id, Action action)
            throws SQLException, IOException {
        try {
            WebUtil.flash(req, "success", action.run());
        } catch (BizException e) {
            if (e.getHttpStatus() != 400) {
                throw e;
            }
            WebUtil.flash(req, "error", e.getMessage());
        }
        String back = WebUtil.param(req, "back");
        String query = back != null && SAFE_QUERY.matcher(back).matches() ? "?" + back : "";
        WebUtil.redirect(req, resp, LIST_PATH + query + "#u-" + id);
    }

    private void showForm(HttpServletRequest req, HttpServletResponse resp, String username, String realName, Role role,
                          String error) throws ServletException, IOException {
        req.setAttribute("username", username);
        req.setAttribute("realName", realName);
        req.setAttribute("role", role == null ? Role.STUDENT : role);
        req.setAttribute("roles", Role.values());
        req.setAttribute("defaultPassword", UserService.DEFAULT_PASSWORD);
        req.setAttribute("error", error);
        WebUtil.forward(req, resp, "admin/user-form");
    }

    @FunctionalInterface
    private interface Action {
        String run() throws SQLException;
    }
}
