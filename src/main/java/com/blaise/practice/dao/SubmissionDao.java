package com.blaise.practice.dao;

import com.blaise.practice.model.PracticeStatus;
import com.blaise.practice.model.Submission;
import com.blaise.practice.model.SubmissionStatus;
import com.blaise.practice.util.DbUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 作答记录（submission），唯一键 (practice_id, student_id)。所有查询都带 student_id（当前学生取自 Session），
 * 学生只能读写自己的记录。时间和 PracticeDao 一样用 LocalDateTime 读写、由 Java 传入“现在”。
 */
public class SubmissionDao {

    /**
     * 开始作答：插入一条作答中的记录；已有记录（重复点“开始”、两个标签页同时点）时影响 0 行，不报错。
     * 用 ON DUPLICATE KEY UPDATE 而不是 INSERT IGNORE：只吞掉唯一键冲突，外键等其他错误照常抛出。
     * started_at 显式传入，不用表上的 CURRENT_TIMESTAMP 默认值（数据库时区和 JVM 可能不一致）。
     */
    public int insertIfAbsent(long practiceId, long studentId, LocalDateTime now) throws SQLException {
        String sql = """
                INSERT INTO submission (practice_id, student_id, status, started_at) VALUES (?, ?, 'IN_PROGRESS', ?)
                ON DUPLICATE KEY UPDATE id = id
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, practiceId);
            ps.setLong(2, studentId);
            ps.setObject(3, now);
            return ps.executeUpdate();
        }
    }

    public Submission find(long practiceId, long studentId) throws SQLException {
        String sql = """
                SELECT id, practice_id, student_id, status, started_at, submitted_at, auto_submitted,
                       objective_score, subjective_score, total_score
                FROM submission WHERE practice_id = ? AND student_id = ?
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, practiceId);
            ps.setLong(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /**
     * 保存答案前在事务里锁住自己的作答记录（FOR UPDATE OF s，只锁 submission），顺带取练习的截止时间。
     * 交卷时的 UPDATE … WHERE status = 'IN_PROGRESS' 也要拿这一行的锁，所以保存和交卷排队执行：
     * 交卷之后到达的保存会看到状态已经不是作答中。没有记录返回 null。
     */
    public Locked lockForAnswer(long practiceId, long studentId) throws SQLException {
        String sql = """
                SELECT s.id, s.status, p.end_at FROM submission s JOIN practice p ON p.id = s.practice_id
                WHERE s.practice_id = ? AND s.student_id = ?
                FOR UPDATE OF s
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, practiceId);
            ps.setLong(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new Locked(rs.getLong("id"), SubmissionStatus.valueOf(rs.getString("status")),
                        rs.getObject("end_at", LocalDateTime.class));
            }
        }
    }

    /**
     * 交卷（spec §3.3）：带状态条件的 UPDATE，影响 0 行说明已经交过（双击、两个标签页、和自动交卷撞车）。
     * 这条语句会拿到作答记录的行锁，正在执行的自动保存（{@link #lockForAnswer}）先保存完，之后到达的保存看到已交卷。
     */
    public int markSubmitted(long id, long studentId, LocalDateTime now, boolean auto) throws SQLException {
        String sql = """
                UPDATE submission SET status = 'SUBMITTED', submitted_at = ?, auto_submitted = ?
                WHERE id = ? AND student_id = ? AND status = 'IN_PROGRESS'
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, now);
            ps.setBoolean(2, auto);
            ps.setLong(3, id);
            ps.setLong(4, studentId);
            return ps.executeUpdate();
        }
    }

    /**
     * 判分完成后回写分数和状态（和 {@link #markSubmitted} 在同一个事务里）。
     * 只有客观题时 status 为已出分、total 等于客观题得分；含简答题时为待复核、total 为 null。
     */
    public void writeScores(long id, SubmissionStatus status, BigDecimal objective, BigDecimal total) throws SQLException {
        String sql = """
                UPDATE submission SET status = ?, objective_score = ?, total_score = ?
                WHERE id = ? AND status = 'SUBMITTED'
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setBigDecimal(2, objective);
            ps.setBigDecimal(3, total);
            ps.setLong(4, id);
            if (ps.executeUpdate() != 1) {
                throw new IllegalStateException("回写分数时作答记录 " + id + " 不是已交卷状态");
            }
        }
    }

    /**
     * 简答题全部复核完：写入主观题得分和总分，待复核 → 已出分（spec §3.3）。和复核写分在同一个事务里，
     * 调用方已锁住这一行（{@code AnswerRecordDao#lockForReview}）。
     */
    public void finishReview(long id, BigDecimal subjective, BigDecimal total) throws SQLException {
        String sql = """
                UPDATE submission SET status = 'GRADED', subjective_score = ?, total_score = ?
                WHERE id = ? AND status = 'PENDING_REVIEW'
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, subjective);
            ps.setBigDecimal(2, total);
            ps.setLong(3, id);
            if (ps.executeUpdate() != 1) {
                throw new IllegalStateException("出分时作答记录 " + id + " 不是待复核状态");
            }
        }
    }

    /**
     * 复核首页：一名教师任教课程里有待复核答卷的练习，每次练习一行，带待复核的答卷数、还没复核的简答题数和 AI 建议的进度。
     * 截止早的在前。
     */
    public List<ReviewOverview> findReviewOverview(long teacherId) throws SQLException {
        String sql = """
                SELECT p.id, p.title, p.status, p.end_at, c.name AS course_name,
                       COUNT(DISTINCT s.id) AS submissions,
                       SUM(ar.is_correct IS NULL) AS answers,
                       SUM(ar.is_correct IS NULL AND ar.ai_status = 'PENDING') AS ai_pending,
                       SUM(ar.is_correct IS NULL AND ar.ai_status = 'DONE') AS ai_done,
                       SUM(ar.is_correct IS NULL AND ar.ai_status = 'FAILED') AS ai_failed
                FROM submission s
                JOIN practice p ON p.id = s.practice_id
                JOIN course c ON c.id = p.course_id
                JOIN answer_record ar ON ar.submission_id = s.id
                WHERE c.teacher_id = ? AND s.status = 'PENDING_REVIEW'
                GROUP BY p.id, p.title, p.status, p.end_at, c.name
                ORDER BY p.end_at, p.id
                """;
        List<ReviewOverview> list = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new ReviewOverview(rs.getLong("id"), rs.getString("title"), rs.getString("course_name"),
                            PracticeStatus.valueOf(rs.getString("status")), rs.getObject("end_at", LocalDateTime.class),
                            rs.getInt("submissions"), rs.getInt("answers"), rs.getInt("ai_pending"),
                            rs.getInt("ai_done"), rs.getInt("ai_failed")));
                }
            }
        }
        return list;
    }

    /** {@link #findReviewOverview} 的一行。 */
    public record ReviewOverview(long practiceId, String title, String courseName, PracticeStatus status, LocalDateTime endAt,
                                 int submissions, int answers, int aiPending, int aiDone, int aiFailed) {
        private static final DateTimeFormatter TEXT = DateTimeFormatter.ofPattern("MM-dd HH:mm");

        public long getPracticeId() {
            return practiceId;
        }

        public String getTitle() {
            return title;
        }

        public String getCourseName() {
            return courseName;
        }

        public PracticeStatus getStatus() {
            return status;
        }

        public String getEndAtText() {
            return endAt.format(TEXT);
        }

        public int getSubmissions() {
            return submissions;
        }

        public int getAnswers() {
            return answers;
        }

        public int getAiPending() {
            return aiPending;
        }

        public int getAiDone() {
            return aiDone;
        }

        public int getAiFailed() {
            return aiFailed;
        }
    }

    /**
     * 定时任务：截止时间已到、还在作答中的记录，等着自动交卷。按截止时间判断而不是按练习状态，
     * 这样不依赖“先把练习改成已截止”这一步有没有成功。只读，不加锁：真正交卷时还要过 {@link #markSubmitted} 的状态条件。
     */
    public List<Overdue> findOverdue(LocalDateTime now) throws SQLException {
        String sql = """
                SELECT s.id, s.practice_id, s.student_id, p.course_id FROM submission s
                JOIN practice p ON p.id = s.practice_id
                WHERE s.status = 'IN_PROGRESS' AND p.end_at <= ?
                ORDER BY s.id
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, now);
            List<Overdue> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Overdue(rs.getLong("id"), rs.getLong("practice_id"), rs.getLong("student_id"),
                            rs.getLong("course_id")));
                }
            }
            return list;
        }
    }

    /** {@link #findOverdue} 的结果：要自动交卷的作答记录，以及判分需要的练习和课程。 */
    public record Overdue(long id, long practiceId, long studentId, long courseId) {
    }

    /** {@link #lockForAnswer} 的结果：作答记录 id、当前状态、练习截止时间。 */
    public record Locked(long id, SubmissionStatus status, LocalDateTime endAt) {
    }

    private Submission map(ResultSet rs) throws SQLException {
        Submission s = new Submission();
        s.setId(rs.getLong("id"));
        s.setPracticeId(rs.getLong("practice_id"));
        s.setStudentId(rs.getLong("student_id"));
        s.setStatus(SubmissionStatus.valueOf(rs.getString("status")));
        s.setStartedAt(rs.getObject("started_at", LocalDateTime.class));
        s.setSubmittedAt(rs.getObject("submitted_at", LocalDateTime.class));
        s.setAutoSubmitted(rs.getBoolean("auto_submitted"));
        s.setObjectiveScore(rs.getBigDecimal("objective_score"));
        s.setSubjectiveScore(rs.getBigDecimal("subjective_score"));
        s.setTotalScore(rs.getBigDecimal("total_score"));
        return s;
    }
}
