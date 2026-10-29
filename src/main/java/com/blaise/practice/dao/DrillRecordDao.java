package com.blaise.practice.dao;

import com.blaise.practice.util.DbUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;

/** 专项练习记录（drill_record）：每答一题一条。读的时候带 student_id，只查得到自己的记录。 */
public class DrillRecordDao {

    /** @param answer 学生的答案，“不会，看答案”时为 null */
    public long insert(long studentId, long courseId, long kpId, long questionId, String answer, boolean correct,
                       LocalDateTime now) throws SQLException {
        String sql = """
                INSERT INTO drill_record (student_id, course_id, kp_id, question_id, answer, is_correct, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            ps.setLong(3, kpId);
            ps.setLong(4, questionId);
            ps.setString(5, answer);
            ps.setBoolean(6, correct);
            ps.setObject(7, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    /** 数据归属校验：只能查自己的记录；不存在返回 null。 */
    public Record findOwned(long id, long studentId) throws SQLException {
        String sql = "SELECT id, question_id, answer, is_correct FROM drill_record WHERE id = ? AND student_id = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? new Record(rs.getLong("id"), rs.getLong("question_id"), rs.getString("answer"),
                        rs.getBoolean("is_correct")) : null;
            }
        }
    }

    public record Record(long id, long questionId, String answer, boolean correct) {
    }
}
