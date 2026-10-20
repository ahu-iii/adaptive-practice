package com.blaise.practice.dao;

import com.blaise.practice.model.KnowledgePoint;
import com.blaise.practice.util.DbUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class KnowledgePointDao {

    /** 带上级名称和直接挂在上面的题目数。 */
    private static final String SELECT = """
            SELECT kp.id, kp.course_id, kp.parent_id, kp.name, kp.sort,
                   p.name AS parent_name,
                   (SELECT COUNT(*) FROM question q WHERE q.kp_id = kp.id) AS question_count
            FROM knowledge_point kp
            LEFT JOIN knowledge_point p ON p.id = kp.parent_id
            """;

    /** 按“一级排序、二级排序”的顺序返回扁平列表，组装成树在 Service 里做。 */
    public List<KnowledgePoint> findByCourse(long courseId) throws SQLException {
        String sql = SELECT + """
                 WHERE kp.course_id = ?
                 ORDER BY COALESCE(p.sort, kp.sort), COALESCE(p.id, kp.id), kp.parent_id IS NOT NULL, kp.sort, kp.id
                """;
        return list(sql, courseId);
    }

    /** 教师所有课程的知识点，题目表单的下拉框用。 */
    public List<KnowledgePoint> findByTeacher(long teacherId) throws SQLException {
        String sql = SELECT + """
                 JOIN course c ON c.id = kp.course_id
                 WHERE c.teacher_id = ?
                 ORDER BY kp.course_id, COALESCE(p.sort, kp.sort), COALESCE(p.id, kp.id), kp.parent_id IS NOT NULL, kp.sort, kp.id
                """;
        return list(sql, teacherId);
    }

    /** 数据归属校验：知识点所在课程必须是这位教师任教的。 */
    public KnowledgePoint findOwned(long id, long teacherId) throws SQLException {
        String sql = SELECT + " JOIN course c ON c.id = kp.course_id WHERE kp.id = ? AND c.teacher_id = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** 同一上级下按排序号排列的兄弟节点（含自己）。 */
    public List<KnowledgePoint> findSiblings(long courseId, Long parentId) throws SQLException {
        String sql = SELECT + " WHERE kp.course_id = ? AND kp.parent_id <=> ? ORDER BY kp.sort, kp.id";
        List<KnowledgePoint> list = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            setNullableLong(ps, 2, parentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    public long insert(KnowledgePoint kp) throws SQLException {
        String sql = "INSERT INTO knowledge_point (course_id, parent_id, name, sort) VALUES (?, ?, ?, ?)";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, kp.getCourseId());
            setNullableLong(ps, 2, kp.getParentId());
            ps.setString(3, kp.getName());
            ps.setInt(4, kp.getSort());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public void rename(long id, String name) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE knowledge_point SET name = ? WHERE id = ?")) {
            ps.setString(1, name);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    public void updateSort(long id, int sort) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE knowledge_point SET sort = ? WHERE id = ?")) {
            ps.setInt(1, sort);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    public void delete(long id) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM knowledge_point WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    public int countChildren(long id) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM knowledge_point WHERE parent_id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private List<KnowledgePoint> list(String sql, long param) throws SQLException {
        List<KnowledgePoint> list = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    private static void setNullableLong(PreparedStatement ps, int index, Long value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.BIGINT);
        } else {
            ps.setLong(index, value);
        }
    }

    private KnowledgePoint map(ResultSet rs) throws SQLException {
        KnowledgePoint kp = new KnowledgePoint();
        kp.setId(rs.getLong("id"));
        kp.setCourseId(rs.getLong("course_id"));
        long parentId = rs.getLong("parent_id");
        kp.setParentId(rs.wasNull() ? null : parentId);
        kp.setName(rs.getString("name"));
        kp.setSort(rs.getInt("sort"));
        kp.setParentName(rs.getString("parent_name"));
        kp.setQuestionCount(rs.getInt("question_count"));
        return kp;
    }
}
