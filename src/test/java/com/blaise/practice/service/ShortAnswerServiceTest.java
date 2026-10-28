package com.blaise.practice.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ShortAnswerServiceTest {

    private static final BigDecimal FULL = new BigDecimal("10.0");

    @Test
    void reviewScoreBetweenZeroAndFull() {
        assertEquals(new BigDecimal("0.0"), ShortAnswerService.parseReviewScore("0", FULL));
        assertEquals(new BigDecimal("0.0"), ShortAnswerService.parseReviewScore("０", FULL));
        assertEquals(new BigDecimal("7.5"), ShortAnswerService.parseReviewScore(" 7.5 ", FULL));
        assertEquals(new BigDecimal("10.0"), ShortAnswerService.parseReviewScore("10", FULL));
        assertEquals(new BigDecimal("6.0"), ShortAnswerService.parseReviewScore("６", FULL), "全角数字");
    }

    @Test
    void invalidReviewScores() {
        assertNull(ShortAnswerService.parseReviewScore("10.5", FULL), "超过满分");
        assertNull(ShortAnswerService.parseReviewScore("-1", FULL));
        assertNull(ShortAnswerService.parseReviewScore("7.25", FULL), "最多一位小数");
        assertNull(ShortAnswerService.parseReviewScore("七", FULL));
        assertNull(ShortAnswerService.parseReviewScore("", FULL));
        assertNull(ShortAnswerService.parseReviewScore(null, FULL));
    }
}
