package com.blaise.wrongbook.model;

import java.io.Serializable;

/** 放进 Session 的登录信息，只保留权限判断需要的字段，不含密码哈希。 */
public class LoginUser implements Serializable {

    private static final long serialVersionUID = 1L;

    private final long id;
    private final String username;
    private final String realName;
    private final Role role;

    public LoginUser(long id, String username, String realName, Role role) {
        this.id = id;
        this.username = username;
        this.realName = realName;
        this.role = role;
    }

    public static LoginUser of(User user) {
        return new LoginUser(user.getId(), user.getUsername(), user.getRealName(), user.getRole());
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
}
