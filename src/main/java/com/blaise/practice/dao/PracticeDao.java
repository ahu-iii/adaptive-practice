package com.blaise.practice.dao;

import com.blaise.practice.model.Practice;
import com.blaise.practice.model.PracticeStatus;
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
 * 练习。教师端的查询联表 course 并带上 c.teacher_id = ?（数据归属校验）；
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
}
