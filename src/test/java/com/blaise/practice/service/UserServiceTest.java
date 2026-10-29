package com.blaise.practice.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserServiceTest {

    @Test
    void usernameAcceptsStudentNumbersAndCommonSymbols() {
        assertTrue(UserService.validUsername("20260101"));
        assertTrue(UserService.validUsername("teacher_3"));
        assertTrue(UserService.validUsername("li.si-2"));
        assertTrue(UserService.validUsername("abc"), "最短 3 位");
        assertTrue(UserService.validUsername("a".repeat(30)), "最长 30 位");
    }

    @Test
    void usernameRejectsTooShortTooLongAndOtherCharacters() {
        assertFalse(UserService.validUsername(null));
        assertFalse(UserService.validUsername("ab"));
        assertFalse(UserService.validUsername("a".repeat(31)));
        assertFalse(UserService.validUsername("张三"), "中文名写在姓名里，用户名只用字母数字");
        assertFalse(UserService.validUsername("a b c"));
        assertFalse(UserService.validUsername("x'; DROP TABLE user;--"));
    }

    @Test
    void cannotDisableYourself() {
        // 在查数据库之前就拦下，不依赖连接池
        BizException e = assertThrows(BizException.class,
                () -> new UserService().setStatus(1, com.blaise.practice.model.UserStatus.DISABLED, 1));
        assertTrue(e.getMessage().contains("自己"));
    }
}
