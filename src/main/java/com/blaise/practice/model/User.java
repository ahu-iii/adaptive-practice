package com.blaise.practice.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class User {

    private Long id;
    private String username;
    private String passwordHash;
    private String realName;
    private Role role;
    private UserStatus status;
    /** 还在用初始密码（新建或被管理员重置后），登录后必须先改密码。 */
    private boolean mustChangePassword;
    private LocalDateTime createdAt;
    /** 用户管理列表用：教师是任教的课程数，学生是选课数，管理员为 0。 */
    private int courseCount;

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public String getRoleLabel() {
        return role == null ? "" : role.getLabel();
    }

    public String getCreatedAtText() {
        return createdAt == null ? "" : createdAt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getRealName() {
        return realName;
    }

    public void setRealName(String realName) {
        this.realName = realName;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public UserStatus getStatus() {
        return status;
    }

    public void setStatus(UserStatus status) {
        this.status = status;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public void setMustChangePassword(boolean mustChangePassword) {
        this.mustChangePassword = mustChangePassword;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public int getCourseCount() {
        return courseCount;
    }

    public void setCourseCount(int courseCount) {
        this.courseCount = courseCount;
    }
}
