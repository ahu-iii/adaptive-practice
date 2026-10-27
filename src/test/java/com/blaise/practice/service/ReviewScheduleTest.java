package com.blaise.practice.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    @Test
    void correctReviewsMoveToTheNextStageUntilMastered() {
        ReviewSchedule s = ReviewSchedule.parse(ReviewSchedule.DEFAULT_INTERVALS);
        ReviewSchedule.Progress first = s.afterReview(1, 0, true, NOW);
        assertEquals(new ReviewSchedule.Progress(false, 2, 1, LocalDateTime.of(2026, 10, 29, 0, 0)), first, "第 2 阶段隔 2 天");
        ReviewSchedule.Progress second = s.afterReview(2, 1, true, NOW);
        assertEquals(new ReviewSchedule.Progress(false, 3, 2, LocalDateTime.of(2026, 10, 31, 0, 0)), second, "第 3 阶段隔 4 天");
        ReviewSchedule.Progress third = s.afterReview(3, 2, true, NOW);
        assertTrue(third.mastered(), "连续答对 3 次变为已掌握");
        assertNull(third.nextReviewAt(), "已掌握不再安排复习");
    }

    @Test
    void wrongReviewResetsToStageOneTomorrow() {
        ReviewSchedule s = ReviewSchedule.parse(ReviewSchedule.DEFAULT_INTERVALS);
        assertEquals(new ReviewSchedule.Progress(false, 1, 0, LocalDateTime.of(2026, 10, 28, 0, 0)), s.afterReview(3, 2, false, NOW));
    }

    @Test
    void masterStreakAndLastStageAreRespected() {
        ReviewSchedule s = ReviewSchedule.of("1,2", 5);
        ReviewSchedule.Progress p = s.afterReview(2, 3, true, NOW);
        assertEquals(new ReviewSchedule.Progress(false, 2, 4, LocalDateTime.of(2026, 10, 29, 0, 0)), p, "停在最后一阶段，按最后一个间隔");
        assertTrue(s.afterReview(2, 4, true, NOW).mastered());
        assertThrows(IllegalStateException.class, () -> ReviewSchedule.of("1,2", 0));
    }
}
