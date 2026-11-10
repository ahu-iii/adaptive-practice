package com.blaise.practice.model;

import java.io.Serializable;

/** 放进 Session 的登录信息，只保留权限判断需要的字段，不含密码哈希。 */
public class LoginUser implements Serializable {

    private static final long serialVersionUID = 1L;

    private final long id;
    private final String username;
    private final String realName;
    private final Role role;
    /** 还在用初始密码：AuthFilter 只放行改密码页和退出，改完后换一个新的 LoginUser 放回 Session。 */
    private final boolean mustChangePassword;

    public LoginUser(long id, String username, String realName, Role role) {
        this(id, username, realName, role, false);
    }

    public LoginUser(long id, String username, String realName, Role role, boolean mustChangePassword) {
        this.id = id;
        this.username = username;
        this.realName = realName;
        this.role = role;
        this.mustChangePassword = mustChangePassword;
    }

    public static LoginUser of(User user) {
        return new LoginUser(user.getId(), user.getUsername(), user.getRealName(), user.getRole(),
                user.isMustChangePassword());
    }

    public long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getRealName() {
        return realName;
    }

    public Role getRole() {
        return role;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    /** 改完密码后的登录信息。 */
    public LoginUser passwordChanged() {
        return new LoginUser(id, username, realName, role, false);
    }
}
