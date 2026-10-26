package com.blaise.practice.dao;

import com.blaise.practice.model.Course;
import com.blaise.practice.util.DbUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class CourseDao {

    /** 列表页要显示的任课教师和各项计数，用相关子查询算，课程数量很少。 */
    private static final String SELECT_WITH_STATS = """
            SELECT c.id, c.name, c.description, c.teacher_id, c.created_at,
                   u.real_name AS teacher_name,
                   (SELECT COUNT(*) FROM knowledge_point kp WHERE kp.course_id = c.id) AS kp_count,
                   (SELECT COUNT(*) FROM question q WHERE q.course_id = c.id) AS question_count,
                   (SELECT COUNT(*) FROM course_student cs WHERE cs.course_id = c.id) AS student_count
            FROM course c
            JOIN `user` u ON u.id = c.teacher_id
            """;

    public List<Course> findAll() throws SQLException {
        return list(SELECT_WITH_STATS + " ORDER BY c.id", null);
    }

    /** 教师任教的课程。 */
    public List<Course> findByTeacher(long teacherId) throws SQLException {
        return list(SELECT_WITH_STATS + " WHERE c.teacher_id = ? ORDER BY c.id", teacherId);
    }

    /** 学生选的课程。 */
    public List<Course> findByStudent(long studentId) throws SQLException {
        return list(SELECT_WITH_STATS + " JOIN course_student me ON me.course_id = c.id AND me.student_id = ? ORDER BY c.id", studentId);
    }

    public Course findById(long id) throws SQLException {
        List<Course> list = list(SELECT_WITH_STATS + " WHERE c.id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 数据归属校验：只有任课教师本人能查到。 */
    public Course findOwned(long id, long teacherId) throws SQLException {
        String sql = SELECT_WITH_STATS + " WHERE c.id = ? AND c.teacher_id = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public long insert(Course c) throws SQLException {
        String sql = "INSERT INTO course (name, description, teacher_id) VALUES (?, ?, ?)";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, c.getName());
            ps.setString(2, c.getDescription());
            ps.setLong(3, c.getTeacherId());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public int update(Course c) throws SQLException {
        String sql = "UPDATE course SET name = ?, description = ?, teacher_id = ? WHERE id = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getName());
            ps.setString(2, c.getDescription());
            ps.setLong(3, c.getTeacherId());
            ps.setLong(4, c.getId());
            return ps.executeUpdate();
        }
    }

    public int delete(long id) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM course WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate();
        }
    }

    public int countPractices(long courseId) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM practice WHERE course_id = ?")) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    // ---------- 选课关系 course_student ----------

    public List<Long> findStudentIds(long courseId) throws SQLException {
        String sql = "SELECT student_id FROM course_student WHERE course_id = ? ORDER BY student_id";
        List<Long> ids = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
        }
        return ids;
    }

    public void deleteStudents(long courseId) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM course_student WHERE course_id = ?")) {
            ps.setLong(1, courseId);
            ps.executeUpdate();
        }
    }

    public void insertStudents(long courseId, Collection<Long> studentIds) throws SQLException {
        if (studentIds.isEmpty()) {
            return;
        }
        String sql = "INSERT INTO course_student (course_id, student_id) VALUES (?, ?)";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Long studentId : studentIds) {
                ps.setLong(1, courseId);
                ps.setLong(2, studentId);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private List<Course> list(String sql, Long param) throws SQLException {
        List<Course> list = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (param != null) {
                ps.setLong(1, param);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    private Course map(ResultSet rs) throws SQLException {
        Course c = new Course();
        c.setId(rs.getLong("id"));
        c.setName(rs.getString("name"));
        c.setDescription(rs.getString("description"));
        c.setTeacherId(rs.getLong("teacher_id"));
        Timestamp createdAt = rs.getTimestamp("created_at");
        c.setCreatedAt(createdAt == null ? null : createdAt.toLocalDateTime());
        c.setTeacherName(rs.getString("teacher_name"));
        c.setKpCount(rs.getInt("kp_count"));
        c.setQuestionCount(rs.getInt("question_count"));
        c.setStudentCount(rs.getInt("student_count"));
        return c;
    }
}
