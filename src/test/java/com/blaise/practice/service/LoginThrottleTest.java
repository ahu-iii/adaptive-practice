package com.blaise.practice.service;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginThrottleTest {

    private final AtomicLong now = new AtomicLong(1_000_000);
    private final LoginThrottle throttle = new LoginThrottle(now::get);

    private void failTimes(String username, int times) {
        for (int i = 0; i < times; i++) {
            throttle.fail(username);
        }
    }

    @Test
    void fifthFailureLocksForTenMinutes() {
        assertEquals(4, throttle.fail("student1"));
        assertEquals(3, throttle.fail("student1"));
        assertEquals(2, throttle.fail("student1"));
        assertEquals(1, throttle.fail("student1"));
        assertEquals(0, throttle.lockedSeconds("student1"), "第 4 次还没锁");
        assertEquals(0, throttle.fail("student1"));
        assertEquals(600, throttle.lockedSeconds("student1"));
    }

    @Test
    void lockExpiresAndCountingStartsOver() {
        failTimes("student1", 5);
        now.addAndGet(LoginThrottle.LOCK_MILLIS - 1);
        assertEquals(1, throttle.lockedSeconds("student1"), "不足 1 秒也按 1 秒算，不会提示“0 分钟后”");
        now.addAndGet(1);
        assertEquals(0, throttle.lockedSeconds("student1"));
        assertEquals(4, throttle.fail("student1"), "解锁后重新从 1 数，不是再错一次就锁");
    }

    @Test
    void successClearsTheCount() {
        failTimes("student1", 4);
        throttle.clear("student1");
        assertEquals(4, throttle.fail("student1"));
    }

    @Test
    void oldFailuresAreForgotten() {
        failTimes("student1", 4);
        now.addAndGet(LoginThrottle.LOCK_MILLIS + 1);
        assertEquals(4, throttle.fail("student1"));
    }

    @Test
    void usernamesAreCountedSeparatelyIgnoringCaseAndSpaces() {
        failTimes("Student1", 4);
        assertEquals(0, throttle.fail(" student1 "), "数据库比较用户名不区分大小写，换大小写不能绕过");
        assertTrue(throttle.lockedSeconds("STUDENT1") > 0);
        assertEquals(0, throttle.lockedSeconds("student2"));
        assertEquals(4, throttle.fail("student2"));
    }

    @Test
    void lockedMessageRoundsUpToMinutes() {
        assertEquals("密码输错次数太多，请 10 分钟后再试", LoginThrottle.lockedMessage(600));
        assertEquals("密码输错次数太多，请 2 分钟后再试", LoginThrottle.lockedMessage(61));
        assertEquals("密码输错次数太多，请 1 分钟后再试", LoginThrottle.lockedMessage(1));
    }
}
