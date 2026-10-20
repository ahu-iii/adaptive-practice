package com.blaise.practice.model;

import org.junit.jupiter.api.Test;

import static com.blaise.practice.model.QuestionStatus.DISABLED;
import static com.blaise.practice.model.QuestionStatus.ENABLED;
import static com.blaise.practice.model.QuestionStatus.PENDING_REVIEW;
import static com.blaise.practice.model.QuestionStatus.REJECTED;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestionStatusTest {

    @Test
    void enabledAndDisabledToggle() {
        assertTrue(ENABLED.canChangeTo(DISABLED));
        assertTrue(DISABLED.canChangeTo(ENABLED));
    }

    @Test
    void pendingReviewIsApprovedOrRejected() {
        assertTrue(PENDING_REVIEW.canChangeTo(ENABLED));
        assertTrue(PENDING_REVIEW.canChangeTo(REJECTED));
        assertFalse(PENDING_REVIEW.canChangeTo(DISABLED));
    }

    @Test
    void rejectedIsFinalAndNothingGoesBackToReview() {
        for (QuestionStatus s : QuestionStatus.values()) {
            assertFalse(REJECTED.canChangeTo(s));
            assertFalse(s.canChangeTo(PENDING_REVIEW));
        }
        assertFalse(ENABLED.canChangeTo(ENABLED));
    }
}
