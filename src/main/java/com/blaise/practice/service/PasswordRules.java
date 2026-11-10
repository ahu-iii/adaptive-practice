package com.blaise.practice.service;

/** 新密码的规则：8–64 位，同时有字母和数字，不能和用户名一样。 */
public final class PasswordRules {

    public static final int MIN_LENGTH = 8;
    /** BCrypt 只看前 72 字节，留出余量。 */
    public static final int MAX_LENGTH = 64;

    private PasswordRules() {
    }

    /** 不合规则时返回给用户看的原因，合规返回 null。 */
    public static String problem(String password, String username) {
        if (password == null || password.isEmpty()) {
            return "请输入新密码";
        }
        if (password.length() < MIN_LENGTH) {
            return "新密码至少 " + MIN_LENGTH + " 位";
        }
        if (password.length() > MAX_LENGTH) {
            return "新密码不能超过 " + MAX_LENGTH + " 位";
        }
        if (password.chars().noneMatch(Character::isLetter) || password.chars().noneMatch(Character::isDigit)) {
            return "新密码要同时包含字母和数字";
        }
        if (password.equalsIgnoreCase(username)) {
            return "新密码不能和用户名一样";
        }
        return null;
    }
}
