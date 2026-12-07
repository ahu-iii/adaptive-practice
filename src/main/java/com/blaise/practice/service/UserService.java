package com.blaise.practice.service;

import com.blaise.practice.dao.UserDao;
import com.blaise.practice.model.LoginUser;
import com.blaise.practice.model.Page;
import com.blaise.practice.model.Role;
import com.blaise.practice.model.User;
import com.blaise.practice.model.UserStatus;
import com.blaise.practice.util.Env;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.SQLException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 登录、自己改密码，以及管理员的用户管理（spec §2）：新建账号、改姓名、停用 / 启用、重置密码。
 * 账号不删除，只停用：练习、作答、错题、AI 日志都引用用户表。
 */
public class UserService {

    public static final int PAGE_SIZE = 20;

    /** 新建账号和重置密码用的初始密码，配置项 DEFAULT_PASSWORD，默认 123456（和演示账号一致）。 */
    public static final String DEFAULT_PASSWORD = Env.get("DEFAULT_PASSWORD", "123456");

    /** 用户名：3–30 位字母、数字、下划线、点、减号（学号、工号都能放下）。 */
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_.-]{3,30}");

    /**
     * 停用后还登录着的账号：AuthFilter 每次请求看一眼，在这里就让会话失效。只在内存里，
     * 重启后 Session 一般也没了；就算 Tomcat 恢复了旧 Session，账号已停用，下次登录照样被拦。
     */
    private static final Set<Long> REVOKED = ConcurrentHashMap.newKeySet();

    /** 登录失败计数：同一个用户名连错 5 次锁 10 分钟。只在内存里，重启清零。 */
    private static final LoginThrottle THROTTLE = new LoginThrottle();

    private final UserDao userDao = new UserDao();

    /** 用户名或密码错误时统一提示，不暴露“用户名不存在”。 */
    public LoginUser login(String username, String password) throws SQLException {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new BizException("请输入用户名和密码");
        }
        String name = username.trim();
        // 锁定期间连密码都不比对：猜对了也进不来，否则锁定就没有意义
        long locked = THROTTLE.lockedSeconds(name);
        if (locked > 0) {
            throw new BizException(LoginThrottle.lockedMessage(locked));
        }
        User user = userDao.findByUsername(name);
        if (user == null || !BCrypt.checkpw(password, user.getPasswordHash())) {
            // 用户名不存在也照样计数，提示里看不出账号是否存在
            int left = THROTTLE.fail(name);
            throw new BizException(left > 0 ? "用户名或密码错误，还可以再试 " + left + " 次"
                    : LoginThrottle.lockedMessage(THROTTLE.lockedSeconds(name)));
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BizException("账号已被停用，请联系管理员");
        }
        THROTTLE.clear(name);
        return LoginUser.of(user);
    }

    public static boolean isRevoked(long userId) {
        return REVOKED.contains(userId);
    }

    /**
     * 用户自己改密码：先验当前密码，新密码要过 {@link PasswordRules}，并且不能和当前密码、初始密码一样。
     * 改完后不再要求“首次登录改密码”。
     */
    public void changePassword(long userId, String current, String next, String confirm) throws SQLException {
        User u = require(userId);
        if (current == null || current.isEmpty() || !BCrypt.checkpw(current, u.getPasswordHash())) {
            throw new BizException("当前密码不正确");
        }
        String problem = PasswordRules.problem(next, u.getUsername());
        if (problem != null) {
            throw new BizException(problem);
        }
        if (next.equals(current) || next.equals(DEFAULT_PASSWORD)) {
            throw new BizException("新密码不可与当前密码或初始密码相同");
        }
        if (!next.equals(confirm)) {
            throw new BizException("两次输入的新密码不一致");
        }
        userDao.updatePassword(userId, BCrypt.hashpw(next, BCrypt.gensalt()), false);
    }

    // ---------- 用户管理（管理员） ----------

    public Page<User> list(Role role, String keyword, int page) throws SQLException {
        return userDao.findPage(role, keyword, Math.max(page, 1), PAGE_SIZE);
    }

    /** 新建账号，初始密码为 {@link #DEFAULT_PASSWORD}，首次登录必须改。返回新账号。 */
    public User create(String username, String realName, Role role) throws SQLException {
        String name = username == null ? "" : username.trim();
        if (!validUsername(name)) {
            throw new BizException("用户名须为 3–30 位字母、数字、下划线、点或减号（例如学号 20260101）");
        }
        if (role == null) {
            throw new BizException("请选择角色");
        }
        if (userDao.findByUsername(name) != null) {
            throw new BizException("用户名“" + name + "”已存在，请更换其他用户名");
        }
        User u = new User();
        u.setUsername(name);
        u.setRealName(requireRealName(realName));
        u.setRole(role);
        u.setPasswordHash(BCrypt.hashpw(DEFAULT_PASSWORD, BCrypt.gensalt()));
        u.setId(userDao.insert(u));
        return u;
    }

    public User rename(long id, String realName) throws SQLException {
        User u = require(id);
        u.setRealName(requireRealName(realName));
        userDao.updateRealName(id, u.getRealName());
        return u;
    }

    /**
     * 停用或启用。不能停用自己（否则系统可能一个能登录的管理员都没有）。
     * 停用后这个账号已登录的会话在下一次请求时失效；任教的课程和选课记录保留，课程要换老师时在课程管理里改。
     */
    public User setStatus(long id, UserStatus status, long currentUserId) throws SQLException {
        if (status == null) {
            throw new BizException("参数 status 格式不对");
        }
        if (id == currentUserId && status == UserStatus.DISABLED) {
            throw new BizException("不能停用自己的账号");
        }
        User u = require(id);
        if (u.getStatus() == status) {
            throw new BizException("“" + u.getRealName() + "”已经是" + status.getLabel() + "状态");
        }
        userDao.updateStatus(id, status);
        if (status == UserStatus.DISABLED) {
            REVOKED.add(id);
        } else {
            REVOKED.remove(id);
        }
        u.setStatus(status);
        return u;
    }

    /** 重置为初始密码：下次登录必须先改密码，顺便解除登录锁定。 */
    public User resetPassword(long id) throws SQLException {
        User u = require(id);
        userDao.updatePassword(id, BCrypt.hashpw(DEFAULT_PASSWORD, BCrypt.gensalt()), true);
        THROTTLE.clear(u.getUsername());
        return u;
    }

    static boolean validUsername(String username) {
        return username != null && USERNAME.matcher(username).matches();
    }

    private static String requireRealName(String realName) {
        String name = realName == null ? "" : realName.trim();
        if (name.isEmpty()) {
            throw new BizException("请填写姓名");
        }
        if (name.length() > 50) {
            throw new BizException("姓名不能超过 50 字");
        }
        return name;
    }

    private User require(long id) throws SQLException {
        User u = userDao.findById(id);
        if (u == null) {
            throw BizException.notFound("用户不存在");
        }
        return u;
    }
}
