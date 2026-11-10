package com.blaise.practice.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordRulesTest {

    @Test
    void acceptsLettersAndDigitsWithinLength() {
        assertNull(PasswordRules.problem("abcd1234", "student1"));
        assertNull(PasswordRules.problem("错题本2026abc", "student1"), "中文也算字母");
        assertNull(PasswordRules.problem("a1" + "x".repeat(62), "student1"), "最长 64 位");
    }

    @Test
    void rejectsEmptyTooShortAndTooLong() {
        assertNotNull(PasswordRules.problem(null, "student1"));
        assertNotNull(PasswordRules.problem("", "student1"));
        assertTrue(PasswordRules.problem("abc1234", "student1").contains("至少 8 位"));
        assertTrue(PasswordRules.problem("a1" + "x".repeat(63), "student1").contains("不能超过 64 位"));
    }

    @Test
    void requiresBothLettersAndDigits() {
        assertTrue(PasswordRules.problem("12345678", "student1").contains("字母和数字"));
        assertTrue(PasswordRules.problem("abcdefgh", "student1").contains("字母和数字"));
        assertTrue(PasswordRules.problem("!!!!1111", "student1").contains("字母和数字"));
    }

    @Test
    void rejectsPasswordSameAsUsername() {
        assertTrue(PasswordRules.problem("Student1", "student1").contains("用户名"));
        assertTrue(PasswordRules.problem("20260101a", "20260101A").contains("用户名"));
    }
}
