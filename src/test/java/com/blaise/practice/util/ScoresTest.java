package com.blaise.practice.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ScoresTest {

    @Test
    void parsesValidScoresToOneDecimal() {
        assertEquals(new BigDecimal("5.0"), Scores.parse("5"));
        assertEquals(new BigDecimal("2.5"), Scores.parse(" 2.5 "));
        assertEquals(new BigDecimal("0.5"), Scores.parse("0.50"));
        assertEquals(new BigDecimal("100.0"), Scores.parse("100"));
        assertEquals(new BigDecimal("3.5"), Scores.parse("３．５"));
    }

    @Test
    void rejectsOutOfRangeOrTooPrecise() {
        assertNull(Scores.parse("0"));
        assertNull(Scores.parse("0.4"));
        assertNull(Scores.parse("100.5"));
        assertNull(Scores.parse("-2"));
        assertNull(Scores.parse("2.25"));
        assertNull(Scores.parse("两分"));
        assertNull(Scores.parse(""));
        assertNull(Scores.parse(null));
    }

    @Test
    void formatsWithoutTrailingZeros() {
        assertEquals("20", Scores.format(new BigDecimal("20.0")));
        assertEquals("7.5", Scores.format(new BigDecimal("7.5")));
        assertEquals("100", Scores.format(new BigDecimal("100.0")));
        assertEquals("0", Scores.format(BigDecimal.ZERO));
        assertEquals("", Scores.format(null));
    }
}
