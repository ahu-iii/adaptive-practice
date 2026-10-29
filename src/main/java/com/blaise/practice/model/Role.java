package com.blaise.practice.model;

/** 三种角色，以及每种角色独占的 URL 前缀。 */
public enum Role {
    ADMIN("/admin/", "管理员"),
    TEACHER("/teacher/", "教师"),
    STUDENT("/student/", "学生");

    private final String pathPrefix;
    private final String label;

    Role(String pathPrefix, String label) {
        this.pathPrefix = pathPrefix;
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public String pathPrefix() {
        return pathPrefix;
    }

    /** 登录后的首页。 */
    public String homePath() {
        return pathPrefix + "home";
    }

    /** 访问该路径要求的角色；不属于任何角色前缀时返回 null（只要求登录）。 */
    public static Role requiredFor(String path) {
        if (path == null) {
            return null;
        }
        for (Role role : values()) {
            if (path.startsWith(role.pathPrefix)) {
                return role;
            }
        }
        return null;
    }
}
