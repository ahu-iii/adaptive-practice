package com.blaise.practice.dao;

import com.blaise.practice.util.DbUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

/**
 * 每题答案（answer_record），唯一键 (submission_id, question_id)。
 * 这里不做归属校验：调用方（AnswerService）先按 Session 里的学生 id 查到或锁住了自己的作答记录，才拿着它的 id 来读写。
 */
public class AnswerRecordDao {

    /** 一次作答已保存的答案：questionId → answer（清空过的题 answer 为 null）。 */
    public Map<Long, String> findAnswers(long submissionId) throws SQLException {
        Map<Long, String> answers = new HashMap<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT question_id, answer FROM answer_record WHERE submission_id = ?")) {
            ps.setLong(1, submissionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    answers.put(rs.getLong(1), rs.getString(2));
                }
            }
        }
        return answers;
    }

    /** 自动保存：有就改、没有就插（upsert），批量执行。answer 为 null 表示学生清空了这题。 */
    public void upsertAnswers(long submissionId, Map<Long, String> answers) throws SQLException {
        String sql = """
                INSERT INTO answer_record (submission_id, question_id, answer) VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE answer = ?
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Map.Entry<Long, String> e : answers.entrySet()) {
                ps.setLong(1, submissionId);
                ps.setLong(2, e.getKey());
                ps.setString(3, e.getValue());
                ps.setString(4, e.getValue());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
