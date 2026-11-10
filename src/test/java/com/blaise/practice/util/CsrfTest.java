package com.blaise.practice.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsrfTest {

    @Test
    void onlyReadMethodsSkipTheCheck() {
        assertFalse(Csrf.needsCheck("GET"));
        assertFalse(Csrf.needsCheck("HEAD"));
        assertFalse(Csrf.needsCheck("OPTIONS"));
        assertTrue(Csrf.needsCheck("POST"));
        assertTrue(Csrf.needsCheck("PUT"));
        assertTrue(Csrf.needsCheck("DELETE"));
        assertTrue(Csrf.needsCheck("PATCH"));
    }

    @Test
    void tokenMustMatchExactly() {
        String token = Csrf.newToken();
        assertTrue(Csrf.matches(token, token));
        assertFalse(Csrf.matches(token, token + "x"));
        assertFalse(Csrf.matches(token, token.substring(1)));
        assertFalse(Csrf.matches(token, Csrf.newToken()));
    }

    @Test
    void missingTokenNeverMatches() {
        String token = Csrf.newToken();
        assertFalse(Csrf.matches(token, null));
        assertFalse(Csrf.matches(token, ""));
        assertFalse(Csrf.matches(null, null), "会话里没有令牌时，不带令牌的请求也不能过");
        assertFalse(Csrf.matches("", ""));
    }

    @Test
    void tokensAreLongAndRandom() {
        String a = Csrf.newToken();
        assertTrue(a.length() >= 43, "32 字节随机数的 base64url");
        assertTrue(a.matches("[A-Za-z0-9_-]+"), "能直接放进 HTML 属性和请求头");
        assertNotEquals(a, Csrf.newToken());
    }
}
