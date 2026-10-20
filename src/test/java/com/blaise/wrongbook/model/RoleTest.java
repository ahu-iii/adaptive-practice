package com.blaise.wrongbook.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RoleTest {

    @Test
    void requiredRoleFollowsPathPrefix() {
        assertEquals(Role.ADMIN, Role.requiredFor("/admin/users"));
        assertEquals(Role.TEACHER, Role.requiredFor("/teacher/questions"));
        assertEquals(Role.STUDENT, Role.requiredFor("/student/home"));
    }

    @Test
    void sharedPathsOnlyNeedLogin() {
        assertNull(Role.requiredFor("/login"));
        assertNull(Role.requiredFor("/"));
        assertNull(Role.requiredFor(null));
    }

    @Test
    void prefixMustMatchWholeSegment() {
        assertNull(Role.requiredFor("/administrator"));
        assertNull(Role.requiredFor("/students"));
    }

    @Test
    void homePathIsUnderOwnPrefix() {
        assertEquals("/teacher/home", Role.TEACHER.homePath());
    }
}
