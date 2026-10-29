package com.blaise.practice.model;

/** 账号状态：停用的账号不能登录，已登录的会话也会在下一次请求时失效（见 {@code UserService#isRevoked}）。 */
public enum UserStatus {
    ACTIVE("正常", "ok"),
    DISABLED("已停用", "off");

    private final String label;
    private final String chip;

    UserStatus(String label, String chip) {
        this.label = label;
        this.chip = chip;
    }

    public String getLabel() {
        return label;
    }

    public String getChip() {
        return chip;
    }
}
