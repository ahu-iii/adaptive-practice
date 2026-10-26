package com.blaise.practice.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PracticeRulesTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 26, 10, 0);

    @Test
    void endMustBeAfterStart() {
        assertEquals("截止时间必须晚于开始时间", PracticeRules.checkTimes(NOW, NOW, NOW, false));
        assertEquals("截止时间必须晚于开始时间", PracticeRules.checkTimes(NOW, NOW.minusMinutes(1), NOW, false));
        assertNull(PracticeRules.checkTimes(NOW, NOW.plusMinutes(1), NOW, false));
    }

    @Test
    void draftMayHaveAPastDeadlineButPublishingMayNot() {
        LocalDateTime start = NOW.minusDays(3);
        LocalDateTime end = NOW.minusDays(1);
        assertNull(PracticeRules.checkTimes(start, end, NOW, false));
        assertEquals("截止时间必须晚于现在，请重新选择后再发布", PracticeRules.checkTimes(start, end, NOW, true));
    }

    @Test
    void startInThePastMeansOpenRightAfterPublishing() {
        assertNull(PracticeRules.checkTimes(NOW.minusHours(1), NOW.plusDays(7), NOW, true));
    }

    @Test
    void missingTimes() {
        assertEquals("请填写开始时间", PracticeRules.checkTimes(null, NOW, NOW, false));
        assertEquals("请填写截止时间", PracticeRules.checkTimes(NOW, null, NOW, false));
    }

    @Test
    void title() {
        assertEquals("请填写练习标题", PracticeRules.checkTitle("  "));
        assertEquals("标题不能超过 200 字", PracticeRules.checkTitle("题".repeat(201)));
        assertNull(PracticeRules.checkTitle("第一章 Servlet 小测"));
    }
}
