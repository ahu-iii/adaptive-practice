package com.blaise.practice.dao;

import com.blaise.practice.util.DbUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Collection;

/**
 * 错题本（wrong_item），唯一键 (student_id, question_id)：同一道题反复做错只有一条，累加错误次数。
 * 这里不做归属校验：学生 id 由调用方从 Session 或作答记录里取。时间由 Java 传入（见 PracticeDao 的说明）。
 */
public class WrongItemDao {

    /**
     * 做错的题收进错题本（spec §3.4）：第一次做错插入，复习中、第 1 阶段；
     * 已经在错题本里（复习中或已掌握）的，错误次数 +1，阶段重置为 1、连续答对清零，重新按第 1 阶段安排复习。
     * 错因分析（ai_*）是按题缓存的，再次做错不清掉。
     *
     * @param nextReviewAt 第 1 阶段的复习时间（{@code ReviewSchedule#nextReviewAt}）
     */
    public void recordWrong(long studentId, long courseId, Collection<Long> questionIds,
                            LocalDateTime nextReviewAt, LocalDateTime now) throws SQLException {
        if (questionIds.isEmpty()) {
            return;
        }
        String sql = """
                INSERT INTO wrong_item (student_id, question_id, course_id, wrong_count, status, review_stage,
                                        correct_streak, next_review_at, last_wrong_at)
                VALUES (?, ?, ?, 1, 'REVIEWING', 1, 0, ?, ?)
                ON DUPLICATE KEY UPDATE wrong_count = wrong_count + 1, status = 'REVIEWING', review_stage = 1,
                                        correct_streak = 0, next_review_at = ?, last_wrong_at = ?
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (long questionId : questionIds) {
                ps.setLong(1, studentId);
                ps.setLong(2, questionId);
                ps.setLong(3, courseId);
                ps.setObject(4, nextReviewAt);
                ps.setObject(5, now);
                ps.setObject(6, nextReviewAt);
                ps.setObject(7, now);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
