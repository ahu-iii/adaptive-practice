package com.blaise.practice.dao;

import com.blaise.practice.util.DbUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;

/**
 * 复习记录（review_log）：今日复习里每答一次写一条，用于统计和复习结果页。
 * 读的时候联表 wrong_item 校验归属，只查得到自己错题的记录。
 */
public class ReviewLogDao {

    /** @param answer 学生的答案，“不会，看答案”时为 null */
    public long insert(long wrongItemId, String answer, boolean correct, LocalDateTime now) throws SQLException {
        String sql = "INSERT INTO review_log (wrong_item_id, answer, is_correct, created_at) VALUES (?, ?, ?, ?)";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, wrongItemId);
            ps.setString(2, answer);
            ps.setBoolean(3, correct);
            ps.setObject(4, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    /** 数据归属校验：记录所属的错题必须是这名学生的；不存在返回 null。 */
    public Log findOwned(long id, long studentId) throws SQLException {
        String sql = """
                SELECT r.id, r.wrong_item_id, r.answer, r.is_correct, r.created_at FROM review_log r
                JOIN wrong_item w ON w.id = r.wrong_item_id
                WHERE r.id = ? AND w.student_id = ?
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new Log(rs.getLong("id"), rs.getLong("wrong_item_id"), rs.getString("answer"),
                        rs.getBoolean("is_correct"), rs.getObject("created_at", LocalDateTime.class));
            }
        }
    }

    /** 一条复习记录。 */
    public record Log(long id, long wrongItemId, String answer, boolean correct, LocalDateTime createdAt) {
    }
}
