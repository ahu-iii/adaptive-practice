package com.blaise.practice.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class KpMasteryTest {

    @Test
    void masteryIsAccuracyTimesShareNotUnderReview() {
        assertEquals(53, KpMastery.percent(10, 7, 8, 2), "70% × (1 − 2/8) = 52.5%，四舍五入");
        assertEquals(70, KpMastery.percent(10, 7, 8, 0), "错题都掌握了，等于正确率");
        assertEquals(100, KpMastery.percent(4, 4, 4, 0));
        assertEquals(0, KpMastery.percent(3, 0, 3, 3));
    }

    @Test
    void reviewingShareIsCappedAtOne() {
        assertEquals(0, KpMastery.percent(2, 1, 1, 3), "复习中的题比作答过的多（数据不一致）时按全部算");
    }

    @Test
    void noAttemptsMeansNoMastery() {
        KpMastery m = new KpMastery(new KnowledgePoint(), 0, 0, 0, 0);
        assertNull(m.getPercent());
        assertNull(m.getAccuracyPercent());
        assertEquals("", m.getLevelLabel());
        assertEquals("off", m.getLevelChip());
    }

    @Test
    void levelsUseEightyAndSixty() {
        assertEquals("掌握较好", new KpMastery(null, 5, 4, 5, 0).getLevelLabel());
        assertEquals("ok", new KpMastery(null, 5, 4, 5, 0).getLevelChip());
        assertEquals("一般", new KpMastery(null, 10, 6, 10, 0).getLevelLabel());
        assertEquals("薄弱", new KpMastery(null, 10, 7, 8, 2).getLevelLabel());
        assertEquals("warn", new KpMastery(null, 10, 7, 8, 2).getLevelChip());
    }
}
