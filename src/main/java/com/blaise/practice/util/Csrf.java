package com.blaise.practice.util;

import jakarta.servlet.http.HttpSession;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * CSRF 令牌（同步令牌模式）：每个会话一个随机令牌，页面把它放进表单隐藏域或请求头，
 * 写操作由 CsrfFilter 比对。别的网站能让浏览器带着 Cookie 发请求，但读不到这个令牌。
 */
public final class Csrf {

    /** 会话属性名，JSP 里用 ${sessionScope.csrfToken} 取。 */
    public static final String SESSION_KEY = "csrfToken";
    /** 表单隐藏域的名字（&lt;ui:csrf/&gt; 输出）。 */
    public static final String PARAM = "_csrf";
    /** AJAX 用的请求头（app.js 的 api() 自动带上）。 */
    public static final String HEADER = "X-CSRF-Token";

    private static final SecureRandom RANDOM = new SecureRandom();

    private Csrf() {
    }

    /** 取会话里的令牌，没有就生成一个。 */
    public static String ensure(HttpSession session) {
        String token = (String) session.getAttribute(SESSION_KEY);
        return token != null ? token : rotate(session);
    }

    /** 换一个新令牌。登录成功后调用：登录前页面上的令牌随之作废。 */
    public static String rotate(HttpSession session) {
        String token = newToken();
        session.setAttribute(SESSION_KEY, token);
        return token;
    }

    static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** GET / HEAD / OPTIONS 不改数据，不用校验；其余方法都要带令牌。 */
    public static boolean needsCheck(String method) {
        return !("GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method));
    }

    /** 比对令牌，耗时与内容无关；任何一边为空都算不匹配。 */
    public static boolean matches(String expected, String actual) {
        if (expected == null || expected.isEmpty() || actual == null || actual.isEmpty()) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }
}
