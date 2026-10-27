package com.blaise.practice.dao;

import com.blaise.practice.util.DbUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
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

    /**
     * 判分结果：每道题写一行。学生从没碰过的题没有记录，这里补插一行（answer 为 NULL、0 分），
     * 成绩页和教师复核都能按题拿到完整的一份。客观题的 final_score 等于自动判的 score；简答题三项都是 NULL，等复核。
     */
    public void writeGrades(long submissionId, List<Grade> grades) throws SQLException {
        String sql = """
                INSERT INTO answer_record (submission_id, question_id, answer, is_correct, score, final_score)
                VALUES (?, ?, NULL, ?, ?, ?)
                ON DUPLICATE KEY UPDATE is_correct = ?, score = ?, final_score = ?
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Grade g : grades) {
                ps.setLong(1, submissionId);
                ps.setLong(2, g.questionId());
                ps.setObject(3, g.correct());
                ps.setBigDecimal(4, g.score());
                ps.setBigDecimal(5, g.score());
                ps.setObject(6, g.correct());
                ps.setBigDecimal(7, g.score());
                ps.setBigDecimal(8, g.score());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /** 成绩页用：一次作答每道题的答案和判分结果，questionId → 记录。 */
    public Map<Long, Graded> findGraded(long submissionId) throws SQLException {
        String sql = "SELECT question_id, answer, is_correct, final_score FROM answer_record WHERE submission_id = ?";
        Map<Long, Graded> records = new HashMap<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, submissionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    records.put(rs.getLong("question_id"), new Graded(rs.getString("answer"),
                            rs.getObject("is_correct", Boolean.class), rs.getBigDecimal("final_score")));
                }
            }
        }
        return records;
    }

    /**
     * 掌握度用：一名学生在一门课的练习里（已交卷的答卷、已判分的客观题），按知识点（题目直接挂的那个）统计
     * 作答题次、答对题次、作答过的不同题目数。kpId → 统计。知识点取题库里的当前归属。
     */
    public Map<Long, KpStat> statsByKp(long studentId, long courseId) throws SQLException {
        String sql = """
                SELECT q.kp_id, COUNT(*) AS attempts, SUM(ar.is_correct) AS correct, COUNT(DISTINCT ar.question_id) AS questions
                FROM answer_record ar
                JOIN submission s ON s.id = ar.submission_id
                JOIN practice p ON p.id = s.practice_id
                JOIN question q ON q.id = ar.question_id
                WHERE s.student_id = ? AND p.course_id = ? AND s.status <> 'IN_PROGRESS' AND ar.is_correct IS NOT NULL
                GROUP BY q.kp_id
                """;
        Map<Long, KpStat> stats = new HashMap<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    stats.put(rs.getLong("kp_id"), new KpStat(rs.getInt("attempts"), rs.getInt("correct"), rs.getInt("questions")));
                }
            }
        }
        return stats;
    }

    /** {@link #statsByKp} 的一行。 */
    public record KpStat(int attempts, int correct, int questions) {
    }

    /** 要写入的判分结果；简答题 correct 和 score 为 null。 */
    public record Grade(long questionId, Boolean correct, BigDecimal score) {
    }

    /** 读出来的判分结果；还没判（简答题待复核）时 correct 和 score 为 null。 */
    public record Graded(String answer, Boolean correct, BigDecimal score) {
    }
}
