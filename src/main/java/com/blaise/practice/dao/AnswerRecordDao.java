package com.blaise.practice.dao;

import com.blaise.practice.model.AiStatus;
import com.blaise.practice.model.KpMastery;
import com.blaise.practice.model.QuestionSnapshot;
import com.blaise.practice.model.ShortAnswer;
import com.blaise.practice.model.SubmissionStatus;
import com.blaise.practice.util.DbUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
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
     * 掌握度用：一名学生在一门课里所有判过分的作答，供 {@link KpMastery#tally} 按题取最近一次。
     * 三部分合在一起：已交卷答卷里的每道题（没作答的判过 0 分，也算；还没判分的简答题 is_correct 为 NULL，不算），
     * 时间取交卷时间；今日复习的每次记录，时间取复习时间；专项练习（M6）的每次记录，时间取作答时间。
     * 复习和专项练习都标成 review（时间相同时算它们更晚）。知识点取题库里的当前归属。
     */
    public List<KpMastery.Attempt> findAttempts(long studentId, long courseId) throws SQLException {
        String sql = """
                SELECT e.question_id, q.kp_id, e.is_correct, e.at, e.review FROM (
                    SELECT ar.question_id, ar.is_correct, s.submitted_at AS at, 0 AS review
                    FROM answer_record ar
                    JOIN submission s ON s.id = ar.submission_id
                    JOIN practice p ON p.id = s.practice_id
                    WHERE s.student_id = ? AND p.course_id = ? AND s.status <> 'IN_PROGRESS' AND ar.is_correct IS NOT NULL
                    UNION ALL
                    SELECT w.question_id, r.is_correct, r.created_at AS at, 1 AS review
                    FROM review_log r
                    JOIN wrong_item w ON w.id = r.wrong_item_id
                    WHERE w.student_id = ? AND w.course_id = ?
                    UNION ALL
                    SELECT d.question_id, d.is_correct, d.created_at AS at, 1 AS review
                    FROM drill_record d
                    WHERE d.student_id = ? AND d.course_id = ?
                ) e
                JOIN question q ON q.id = e.question_id
                """;
        List<KpMastery.Attempt> attempts = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            ps.setLong(3, studentId);
            ps.setLong(4, courseId);
            ps.setLong(5, studentId);
            ps.setLong(6, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    attempts.add(new KpMastery.Attempt(rs.getLong("question_id"), rs.getLong("kp_id"),
                            rs.getBoolean("is_correct"), rs.getObject("at", LocalDateTime.class), rs.getBoolean("review")));
                }
            }
        }
        return attempts;
    }

    // ---------- 简答题：AI 建议分（M5） ----------

    /** 交卷判分时（同一个事务里）把作答了的简答题标为“AI 建议分排队中”，事务提交后由 {@code AiTaskQueue} 处理。 */
    public void markAiPending(long submissionId, Collection<Long> questionIds) throws SQLException {
        if (questionIds.isEmpty()) {
            return;
        }
        String sql = "UPDATE answer_record SET ai_status = 'PENDING' WHERE submission_id = ? AND question_id = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (long questionId : questionIds) {
                ps.setLong(1, submissionId);
                ps.setLong(2, questionId);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /** 排队中的 AI 建议分（走 idx_answer_ai 索引），先交的先处理。 */
    public List<Long> findAiPending(int limit) throws SQLException {
        String sql = "SELECT id FROM answer_record WHERE ai_status = 'PENDING' ORDER BY id LIMIT ?";
        List<Long> ids = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
        }
        return ids;
    }

    /** 生成 AI 建议分要用的：学生答案，以及试卷快照里的题目、参考答案和分值。不存在返回 null。 */
    public AiGradeInput findForAiGrade(long id) throws SQLException {
        String sql = """
                SELECT ar.ai_status, ar.answer, pq.snapshot_json, pq.score FROM answer_record ar
                JOIN submission s ON s.id = ar.submission_id
                JOIN practice_question pq ON pq.practice_id = s.practice_id AND pq.question_id = ar.question_id
                WHERE ar.id = ?
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new AiGradeInput(AiStatus.valueOf(rs.getString("ai_status")), rs.getString("answer"),
                        QuestionSnapshot.fromJson(rs.getString("snapshot_json")), rs.getBigDecimal("score"));
            }
        }
    }

    /**
     * 写回 AI 建议分（失败时 score、comment 为 null、状态 FAILED）。只改 ai_* 三列，不碰教师给的 final_score；
     * 带 ai_status = 'PENDING' 条件，同一条被处理两次也只写一次。
     */
    public int writeAiSuggestion(long id, AiStatus status, BigDecimal score, String comment) throws SQLException {
        String sql = "UPDATE answer_record SET ai_status = ?, ai_score = ?, ai_comment = ? WHERE id = ? AND ai_status = 'PENDING'";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setBigDecimal(2, score);
            ps.setString(3, comment);
            ps.setLong(4, id);
            return ps.executeUpdate();
        }
    }

    /** 教师点“生成 / 重新生成”：只对自己课程里、还没有建议（AI 开启前交的卷）或生成失败、还没复核的简答题有效。 */
    public int retryAi(long id, long teacherId) throws SQLException {
        String sql = """
                UPDATE answer_record ar
                JOIN submission s ON s.id = ar.submission_id
                JOIN practice p ON p.id = s.practice_id
                JOIN course c ON c.id = p.course_id
                SET ar.ai_status = 'PENDING'
                WHERE ar.id = ? AND c.teacher_id = ? AND ar.ai_status IN ('NONE', 'FAILED') AND ar.reviewed_by IS NULL
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, teacherId);
            return ps.executeUpdate();
        }
    }

    // ---------- 简答题：教师复核（M5） ----------

    /**
     * 复核前在事务里锁住这道题所在的作答记录（FOR UPDATE OF s，只锁 submission）。
     * 数据归属在 SQL 里校验：只有练习所在课程的任课教师查得到。同一份答卷的几道简答题同时复核时排队执行，
     * 最后一道复核完的那次才看得到“全部复核完”，出分只做一次。不存在或不是自己课程的返回 null。
     */
    public ReviewTarget lockForReview(long id, long teacherId) throws SQLException {
        String sql = """
                SELECT ar.id, ar.submission_id, ar.question_id, s.student_id, s.practice_id, s.status, p.course_id,
                       pq.snapshot_json, pq.score
                FROM answer_record ar
                JOIN submission s ON s.id = ar.submission_id
                JOIN practice p ON p.id = s.practice_id
                JOIN course c ON c.id = p.course_id
                JOIN practice_question pq ON pq.practice_id = s.practice_id AND pq.question_id = ar.question_id
                WHERE ar.id = ? AND c.teacher_id = ?
                FOR UPDATE OF s
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new ReviewTarget(rs.getLong("id"), rs.getLong("submission_id"), rs.getLong("question_id"),
                        rs.getLong("student_id"), rs.getLong("practice_id"), rs.getLong("course_id"),
                        SubmissionStatus.valueOf(rs.getString("status")),
                        QuestionSnapshot.fromJson(rs.getString("snapshot_json")), rs.getBigDecimal("score"));
            }
        }
    }

    /** 写入教师给的最终分。只有满分才算答对（和客观题一致），没满分的在整份答卷出分时收进错题本。 */
    public void writeReview(long id, BigDecimal score, boolean correct, long teacherId, LocalDateTime now) throws SQLException {
        String sql = """
                UPDATE answer_record SET score = ?, final_score = ?, is_correct = ?, reviewed_by = ?, reviewed_at = ?
                WHERE id = ?
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, score);
            ps.setBigDecimal(2, score);
            ps.setBoolean(3, correct);
            ps.setLong(4, teacherId);
            ps.setObject(5, now);
            ps.setLong(6, id);
            ps.executeUpdate();
        }
    }

    /** 一份答卷里还没判分的题数（交卷时客观题已判，只剩没复核的简答题）。 */
    public int countUngraded(long submissionId) throws SQLException {
        return queryInt("SELECT COUNT(*) FROM answer_record WHERE submission_id = ? AND is_correct IS NULL", submissionId);
    }

    /** 一份答卷所有题的最终得分之和。 */
    public BigDecimal sumFinal(long submissionId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(final_score), 0) FROM answer_record WHERE submission_id = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, submissionId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1).setScale(1, RoundingMode.UNNECESSARY);
            }
        }
    }

    /** 一份答卷里教师复核过、没拿满分的简答题，出分时收进错题本。没作答的简答题交卷时已判 0 分、已收录，不在这里。 */
    public List<Long> findReviewedWrong(long submissionId) throws SQLException {
        String sql = "SELECT question_id FROM answer_record WHERE submission_id = ? AND reviewed_by IS NOT NULL AND is_correct = 0";
        List<Long> ids = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, submissionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
        }
        return ids;
    }

    /**
     * 复核页：一次练习里已交卷答卷的简答题答案，按题、再按学生排，没复核的在前。调用方已校验练习归属。
     * 没作答的简答题交卷时已判 0 分（is_correct 不为空），不列出来；M5 之前交的卷里没作答的还是待复核，照样列出，给 0 分即可。
     */
    public List<ShortAnswer> findShortAnswers(long practiceId, Collection<Long> shortQuestionIds) throws SQLException {
        List<ShortAnswer> list = new ArrayList<>();
        if (shortQuestionIds.isEmpty()) {
            return list;
        }
        String in = String.join(",", Collections.nCopies(shortQuestionIds.size(), "?"));
        String sql = """
                SELECT ar.id, ar.question_id, ar.answer, ar.ai_status, ar.ai_score, ar.ai_comment, ar.final_score,
                       ar.reviewed_by, s.status, u.real_name, u.username
                FROM answer_record ar
                JOIN submission s ON s.id = ar.submission_id
                JOIN `user` u ON u.id = s.student_id
                WHERE s.practice_id = ? AND s.status IN ('PENDING_REVIEW', 'GRADED') AND ar.question_id IN (%s)
                  AND (ar.answer IS NOT NULL AND ar.answer <> '' OR ar.is_correct IS NULL)
                ORDER BY ar.question_id, ar.reviewed_by IS NOT NULL, u.username
                """.formatted(in);
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, practiceId);
            int i = 2;
            for (long qid : shortQuestionIds) {
                ps.setLong(i++, qid);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ShortAnswer a = new ShortAnswer();
                    a.setId(rs.getLong("id"));
                    a.setQuestionId(rs.getLong("question_id"));
                    a.setAnswer(rs.getString("answer"));
                    a.setAiStatus(AiStatus.valueOf(rs.getString("ai_status")));
                    a.setAiScore(rs.getBigDecimal("ai_score"));
                    a.setAiCommentJson(rs.getString("ai_comment"));
                    a.setFinalScore(rs.getBigDecimal("final_score"));
                    a.setReviewed(rs.getObject("reviewed_by") != null);
                    a.setSubmissionStatus(SubmissionStatus.valueOf(rs.getString("status")));
                    a.setStudentName(rs.getString("real_name"));
                    a.setStudentUsername(rs.getString("username"));
                    list.add(a);
                }
            }
        }
        return list;
    }

    private static int queryInt(String sql, long id) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** {@link #findForAiGrade} 的结果。 */
    public record AiGradeInput(AiStatus aiStatus, String answer, QuestionSnapshot question, BigDecimal fullScore) {
    }

    /** {@link #lockForReview} 的结果。 */
    public record ReviewTarget(long id, long submissionId, long questionId, long studentId, long practiceId, long courseId,
                               SubmissionStatus submissionStatus, QuestionSnapshot question, BigDecimal fullScore) {
    }

    /** 要写入的判分结果；简答题 correct 和 score 为 null。 */
    public record Grade(long questionId, Boolean correct, BigDecimal score) {
    }

    /** 读出来的判分结果；还没判（简答题待复核）时 correct 和 score 为 null。 */
    public record Graded(String answer, Boolean correct, BigDecimal score) {
    }
}
