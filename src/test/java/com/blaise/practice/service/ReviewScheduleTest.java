package com.blaise.practice.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReviewScheduleTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 27, 21, 40);

    @Test
    void defaultIntervalsAreOneTwoFourSevenFifteenDays() {
        ReviewSchedule s = ReviewSchedule.parse(ReviewSchedule.DEFAULT_INTERVALS);
        assertEquals(5, s.stages());
        assertEquals(LocalDateTime.of(2026, 10, 28, 0, 0), s.nextReviewAt(1, NOW), "第一次做错，明天复习");
        assertEquals(LocalDateTime.of(2026, 10, 29, 0, 0), s.nextReviewAt(2, NOW));
        assertEquals(LocalDateTime.of(2026, 11, 3, 0, 0), s.nextReviewAt(4, NOW));
        assertEquals(LocalDateTime.of(2026, 11, 11, 0, 0), s.nextReviewAt(5, NOW));
        assertEquals(LocalDateTime.of(2026, 11, 11, 0, 0), s.nextReviewAt(9, NOW), "超出最后一阶段按最后一个间隔");
    }

    @Test
    void configIsParsedAndValidated() {
        assertEquals(3, ReviewSchedule.parse("1, 3，10").stages());
        assertThrows(IllegalStateException.class, () -> ReviewSchedule.parse("1,x"));
        assertThrows(IllegalStateException.class, () -> ReviewSchedule.parse("2,2,4"));
        assertThrows(IllegalStateException.class, () -> ReviewSchedule.parse("0,1"));
        assertThrows(IllegalStateException.class, () -> ReviewSchedule.parse(" "));
    }
}
