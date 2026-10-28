package com.blaise.practice.dao;

import com.blaise.practice.model.Practice;
import com.blaise.practice.model.PracticeStatus;
import com.blaise.practice.model.SubmissionStatus;
import com.blaise.practice.util.DbUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 练习。教师端的查询联表 course 并带上 c.teacher_id = ?，学生端的查询联表 course_student 并带上学生 id（数据归属校验）；
 * 改状态的语句都带原状态条件，两个标签页同时操作时只有一个会成功。
 * <p>
 * 时间一律用 LocalDateTime 读写（驱动不做时区换算），“现在”也由 Java 传入而不用 SQL 的 NOW()：
 * 用 Timestamp 时驱动会按 JDBC URL 里的 serverTimezone 换算，JVM 时区和它不一致就会和 NOW() 差出几个小时。
 */
public class PracticeDao {

    /** 题数、总分、已开始作答人数用相关子查询算，一个教师的练习不会很多。 */
    private static final String SELECT_WITH_STATS = """
            SELECT p.id, p.course_id, p.title, p.start_at, p.end_at, p.status, p.created_by, p.published_at,
                   c.name AS course_name,
                   (SELECT COUNT(*) FROM practice_question pq WHERE pq.practice_id = p.id) AS question_count,
                   (SELECT COALESCE(SUM(pq.score), 0) FROM practice_question pq WHERE pq.practice_id = p.id) AS total_score,
                   (SELECT COUNT(*) FROM submission s WHERE s.practice_id = p.id) AS started_count
            FROM practice p
            JOIN course c ON c.id = p.course_id
            """;

    public List<Practice> findByTeacher(long teacherId, Long courseId, PracticeStatus status) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_WITH_STATS).append(" WHERE c.teacher_id = ?");
        List<Object> params = new ArrayList<>();
        params.add(teacherId);
        if (courseId != null) {
            sql.append(" AND p.course_id = ?");
            params.add(courseId);
        }
        if (status != null) {
            sql.append(" AND p.status = ?");
            params.add(status.name());
        }
        sql.append(" ORDER BY p.id DESC");
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            List<Practice> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
            return list;
        }
    }

    public Practice findOwned(long id, long teacherId) throws SQLException {
        String sql = SELECT_WITH_STATS + " WHERE p.id = ? AND c.teacher_id = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /**
     * 在事务里锁住这条练习（行锁，FOR UPDATE OF p 只锁 practice，不锁课程），返回当前状态；
     * 不存在或不是自己的课返回 null。改试卷、发布、撤回都先锁，同一份试卷上的操作排队执行。
     */
    public PracticeStatus lockOwned(long id, long teacherId) throws SQLException {
        String sql = """
                SELECT p.status FROM practice p JOIN course c ON c.id = p.course_id
                WHERE p.id = ? AND c.teacher_id = ?
                FOR UPDATE OF p
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? PracticeStatus.valueOf(rs.getString(1)) : null;
            }
        }
    }

    // ---------- 学生端：只看已选课程里已发布过的练习（草稿看不到），带上自己的作答状态 ----------

    private static final String SELECT_FOR_STUDENT = """
            SELECT p.id, p.course_id, p.title, p.start_at, p.end_at, p.status, p.created_by, p.published_at,
                   c.name AS course_name,
                   (SELECT COUNT(*) FROM practice_question pq WHERE pq.practice_id = p.id) AS question_count,
                   (SELECT COALESCE(SUM(pq.score), 0) FROM practice_question pq WHERE pq.practice_id = p.id) AS total_score,
                   0 AS started_count,
                   s.status AS my_status, s.objective_score AS my_objective_score, s.total_score AS my_total_score
            FROM practice p
            JOIN course c ON c.id = p.course_id
            JOIN course_student cs ON cs.course_id = p.course_id AND cs.student_id = ?
            LEFT JOIN submission s ON s.practice_id = p.id AND s.student_id = ?
            WHERE p.status <> 'DRAFT'
            """;

    /** 已发布的排前面、截止早的在前；已截止的按截止时间倒序。 */
    public List<Practice> findForStudent(long studentId, Long courseId) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_FOR_STUDENT);
        if (courseId != null) {
            sql.append(" AND p.course_id = ?");
        }
        sql.append(" ORDER BY p.status = 'PUBLISHED' DESC, CASE WHEN p.status = 'PUBLISHED' THEN p.end_at END, p.end_at DESC, p.id DESC");
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setLong(1, studentId);
            ps.setLong(2, studentId);
            if (courseId != null) {
                ps.setLong(3, courseId);
            }
            List<Practice> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapForStudent(rs));
                }
            }
            return list;
        }
    }

    /** 数据归属校验：选了这门课的学生才查得到，草稿查不到。 */
    public Practice findVisibleToStudent(long id, long studentId) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_FOR_STUDENT + " AND p.id = ?")) {
            ps.setLong(1, studentId);
            ps.setLong(2, studentId);
            ps.setLong(3, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapForStudent(rs) : null;
            }
        }
    }

    /**
     * 学生开始作答前，在事务里对这条练习加共享锁（FOR SHARE OF p），返回它的状态和作答时间；没选这门课返回 null。
     * 教师撤回时持有排他锁（{@link #lockOwned}），两者互斥：要么撤回先完成、这里读到草稿，
     * 要么这里先插入作答记录、撤回时 {@link #withdrawIfNotStarted} 发现已有人开始。
     */
    public Practice lockForStart(long id, long studentId) throws SQLException {
        String sql = """
                SELECT p.id, p.status, p.start_at, p.end_at FROM practice p
                JOIN course_student cs ON cs.course_id = p.course_id AND cs.student_id = ?
                WHERE p.id = ?
                FOR SHARE OF p
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Practice p = new Practice();
                p.setId(rs.getLong("id"));
                p.setStatus(PracticeStatus.valueOf(rs.getString("status")));
                p.setStartAt(rs.getObject("start_at", LocalDateTime.class));
                p.setEndAt(rs.getObject("end_at", LocalDateTime.class));
                return p;
            }
        }
    }

    public long insert(Practice p) throws SQLException {
        String sql = "INSERT INTO practice (course_id, title, start_at, end_at, status, created_by) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, p.getCourseId());
            ps.setString(2, p.getTitle());
            ps.setObject(3, p.getStartAt());
            ps.setObject(4, p.getEndAt());
            ps.setString(5, PracticeStatus.DRAFT.name());
            ps.setLong(6, p.getCreatedBy());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    /** 只有草稿能改标题和时间。 */
    public int updateDraftInfo(Practice p) throws SQLException {
        String sql = "UPDATE practice SET title = ?, start_at = ?, end_at = ? WHERE id = ? AND status = 'DRAFT'";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getTitle());
            ps.setObject(2, p.getStartAt());
            ps.setObject(3, p.getEndAt());
            ps.setLong(4, p.getId());
            return ps.executeUpdate();
        }
    }

    public int markPublished(long id, LocalDateTime now) throws SQLException {
        String sql = "UPDATE practice SET status = 'PUBLISHED', published_at = ? WHERE id = ? AND status = 'DRAFT'";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, now);
            ps.setLong(2, id);
            return ps.executeUpdate();
        }
    }

    /**
     * 撤回为草稿：只有还没有任何学生开始作答时才允许，判断和修改写在同一条语句里。
     * 学生“开始作答”时会对这条练习加共享锁再插入 submission，和这里的排他锁互斥，不会出现撤回的同时有人开始。
     */
    public int withdrawIfNotStarted(long id) throws SQLException {
        String sql = """
                UPDATE practice SET status = 'DRAFT', published_at = NULL
                WHERE id = ? AND status = 'PUBLISHED'
                  AND NOT EXISTS (SELECT 1 FROM submission s WHERE s.practice_id = ?)
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, id);
            return ps.executeUpdate();
        }
    }

    /**
     * 定时任务：把到截止时间的已发布练习改为已截止（spec §3.2）。“现在”由 Java 传入，见类注释。
     *
     * @return 这一轮截止了几次练习
     */
    public int closeDue(LocalDateTime now) throws SQLException {
        String sql = "UPDATE practice SET status = 'CLOSED' WHERE status = 'PUBLISHED' AND end_at <= ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, now);
            return ps.executeUpdate();
        }
    }

    /**
     * 已截止 → 已出分（spec §3.2）：练习已截止，而且所有作答记录都已出分（简答题都复核完了）。
     * 只有客观题的练习在自动交卷后就满足条件；没人作答的练习也直接出分。
     * 定时任务每分钟对全部练习做一次（practiceId 为 null），教师复核完最后一份答卷时对这一次练习立即做一次。
     *
     * @return 改为已出分的练习数
     */
    public int markScoredIfDone(Long practiceId) throws SQLException {
        String sql = """
                UPDATE practice p SET p.status = 'SCORED'
                WHERE p.status = 'CLOSED'%s
                  AND NOT EXISTS (SELECT 1 FROM submission s WHERE s.practice_id = p.id AND s.status <> 'GRADED')
                """.formatted(practiceId == null ? "" : " AND p.id = ?");
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (practiceId != null) {
                ps.setLong(1, practiceId);
            }
            return ps.executeUpdate();
        }
    }

    public int deleteDraft(long id) throws SQLException {
        return update("DELETE FROM practice WHERE id = ? AND status = 'DRAFT'", id);
    }

    private static int update(String sql, long id) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate();
        }
    }

    private Practice map(ResultSet rs) throws SQLException {
        Practice p = new Practice();
        p.setId(rs.getLong("id"));
        p.setCourseId(rs.getLong("course_id"));
        p.setTitle(rs.getString("title"));
        p.setStartAt(rs.getObject("start_at", LocalDateTime.class));
        p.setEndAt(rs.getObject("end_at", LocalDateTime.class));
        p.setStatus(PracticeStatus.valueOf(rs.getString("status")));
        p.setCreatedBy(rs.getLong("created_by"));
        p.setPublishedAt(rs.getObject("published_at", LocalDateTime.class));
        p.setCourseName(rs.getString("course_name"));
        p.setQuestionCount(rs.getInt("question_count"));
        p.setTotalScore(rs.getBigDecimal("total_score"));
        p.setStartedCount(rs.getInt("started_count"));
        return p;
    }

    private Practice mapForStudent(ResultSet rs) throws SQLException {
        Practice p = map(rs);
        String myStatus = rs.getString("my_status");
        p.setMyStatus(myStatus == null ? null : SubmissionStatus.valueOf(myStatus));
        p.setMyObjectiveScore(rs.getBigDecimal("my_objective_score"));
        p.setMyTotalScore(rs.getBigDecimal("my_total_score"));
        return p;
    }
}
