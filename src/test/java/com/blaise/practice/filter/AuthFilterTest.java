package com.blaise.practice.filter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthFilterTest {

    @Test
    void onlyLoginAndStaticFilesArePublic() {
        assertTrue(AuthFilter.isPublic("/login"));
        assertTrue(AuthFilter.isPublic("/static/css/app.css"));
        assertTrue(AuthFilter.isPublic("/favicon.ico"));
        assertFalse(AuthFilter.isPublic("/logout"));
        assertFalse(AuthFilter.isPublic("/account/password"));
        assertFalse(AuthFilter.isPublic("/student/home"));
        assertFalse(AuthFilter.isPublic("/login/../student/home"));
    }

    @Test
    void beforeChangingInitialPasswordOnlyPasswordPageAndLogoutAreReachable() {
        assertTrue(AuthFilter.allowedBeforePasswordChange("/account/password"));
        assertTrue(AuthFilter.allowedBeforePasswordChange("/logout"));
        assertTrue(AuthFilter.allowedBeforePasswordChange("/static/js/app.js"));
        assertFalse(AuthFilter.allowedBeforePasswordChange("/"));
        assertFalse(AuthFilter.allowedBeforePasswordChange("/student/home"));
        assertFalse(AuthFilter.allowedBeforePasswordChange("/student/practices/save"));
        assertFalse(AuthFilter.allowedBeforePasswordChange("/admin/users/reset"));
        assertFalse(AuthFilter.allowedBeforePasswordChange("/account/password/x"));
    }
}
