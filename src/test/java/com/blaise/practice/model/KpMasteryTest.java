package com.blaise.practice.model;

import com.blaise.practice.model.KpMastery.Attempt;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class KpMasteryTest {

    private static final LocalDateTime DAY1 = LocalDateTime.of(2026, 10, 27, 10, 0);

    private static Attempt practice(long questionId, boolean correct, LocalDateTime at) {
        return new Attempt(questionId, 1L, correct, at, false);
    }

    private static Attempt review(long questionId, boolean correct, LocalDateTime at) {
        return new Attempt(questionId, 1L, correct, at, true);
    }

    @Test
    void masteryIsLatestAccuracyTimesShareNotUnderReview() {
        assertEquals(47, KpMastery.percent(8, 5, 2), "5/8 × (1 − 2/8) = 46.875%，四舍五入");
        assertEquals(63, KpMastery.percent(8, 5, 0), "没有复习中的题，等于最近一次答对的比例");
        assertEquals(0, KpMastery.percent(3, 0, 3));
    }

    @Test
    void wrongQuestionReviewedUntilMasteredReachesOneHundred() {
        // 练习里 2 道题：一道答对，一道答错；答错的那道复习 3 次都答对，变为已掌握（不再是复习中）
        List<Attempt> attempts = List.of(
                practice(1, true, DAY1),
                practice(2, false, DAY1),
                review(2, true, DAY1.plusDays(1)),
                review(2, true, DAY1.plusDays(3)),
                review(2, true, DAY1.plusDays(7)));
        int[] counts = KpMastery.tally(attempts).get(1L);
        assertArrayEquals(new int[]{2, 2}, counts, "两道题最近一次都答对");
        assertEquals(100, KpMastery.percent(counts[0], counts[1], 0));
    }

    @Test
    void reviewingButLatestCorrectIsStillDiscounted() {
        // 复习答对了一次，还在复习中：正确率算对，但第二个因子仍然打折
        int[] counts = KpMastery.tally(List.of(practice(1, false, DAY1), review(1, true, DAY1.plusDays(1)))).get(1L);
        assertArrayEquals(new int[]{1, 1}, counts);
        assertEquals(0, KpMastery.percent(counts[0], counts[1], 1));
    }

    @Test
    void latestAttemptWinsAndReviewWinsATie() {
        Map<Long, int[]> byKp = KpMastery.tally(List.of(
                review(1, true, DAY1.plusDays(1)),
                practice(1, false, DAY1.plusDays(2)),   // 之后在新练习里又做错：以这次为准
                practice(2, false, DAY1),
                review(2, true, DAY1)));                 // 同一时刻：算复习那次
        assertArrayEquals(new int[]{2, 1}, byKp.get(1L));
    }

    @Test
    void attemptsAreGroupedByKnowledgePoint() {
        Map<Long, int[]> byKp = KpMastery.tally(List.of(
                new Attempt(1, 10L, true, DAY1, false),
                new Attempt(2, 10L, false, DAY1, false),
                new Attempt(3, 20L, true, DAY1, false)));
        assertArrayEquals(new int[]{2, 1}, byKp.get(10L));
        assertArrayEquals(new int[]{1, 1}, byKp.get(20L));
    }

    @Test
    void noAttemptsMeansNoMastery() {
        KpMastery m = new KpMastery(new KnowledgePoint(), 0, 0, 0);
        assertNull(m.getPercent());
        assertNull(m.getAccuracyPercent());
        assertEquals("", m.getLevelLabel());
        assertEquals("off", m.getLevelChip());
    }

    @Test
    void levelsUseEightyAndSixty() {
        assertEquals("掌握较好", new KpMastery(null, 5, 4, 0).getLevelLabel());
        assertEquals("ok", new KpMastery(null, 5, 4, 0).getLevelChip());
        assertEquals("一般", new KpMastery(null, 10, 6, 0).getLevelLabel());
        assertEquals("薄弱", new KpMastery(null, 8, 5, 2).getLevelLabel());
        assertEquals("warn", new KpMastery(null, 8, 5, 2).getLevelChip());
    }
}
