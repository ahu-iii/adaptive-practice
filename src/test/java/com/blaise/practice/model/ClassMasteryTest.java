package com.blaise.practice.model;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ClassMasteryTest {

    private static final KnowledgePoint KP = new KnowledgePoint();

    @Test
    void averagesOnlyStudentsWhoAnswered() {
        ClassMastery m = ClassMastery.of(KP, Arrays.asList(40, null, 75, 90, null));
        assertEquals(5, m.getEnrolled());
        assertEquals(3, m.getAnswered());
        assertEquals(68, m.getAverage(), "(40 + 75 + 90) / 3 = 68.3，没作答的两人不算 0 分");
        assertEquals(1, m.getWeak(), "只有 40% 低于 60%");
        assertEquals("一般", m.getLevelLabel());
    }

    @Test
    void roundsHalfUp() {
        assertEquals(51, ClassMastery.of(KP, List.of(50, 51)).getAverage(), "50.5 四舍五入为 51");
    }

    @Test
    void weakThresholdIsExclusive() {
        ClassMastery m = ClassMastery.of(KP, List.of(59, 60));
        assertEquals(1, m.getWeak(), "60% 不算薄弱，59% 算");
    }

    @Test
    void nobodyAnsweredHasNoAverage() {
        ClassMastery m = ClassMastery.of(KP, Arrays.asList(null, null));
        assertEquals(2, m.getEnrolled());
        assertEquals(0, m.getAnswered());
        assertNull(m.getAverage());
        assertEquals(0, m.getWeak());
        assertEquals("off", m.getLevelChip());
    }

    @Test
    void emptyClass() {
        ClassMastery m = ClassMastery.of(KP, List.of());
        assertEquals(0, m.getEnrolled());
        assertNull(m.getAverage());
    }
}
