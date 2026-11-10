package com.blaise.practice.dao;

import com.blaise.practice.model.Page;
import com.blaise.practice.model.Role;
import com.blaise.practice.model.User;
import com.blaise.practice.model.UserStatus;
import com.blaise.practice.util.DbUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/** 用户表。账号不物理删除（练习、作答、错题都引用它），只停用。 */
public class UserDao {

    private static final String COLUMNS =
            "id, username, password_hash, real_name, role, status, must_change_password, created_at";

    public User findByUsername(String username) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM `user` WHERE username = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** 某个角色下的正常账号，按 id 排序。课程表单里选任课教师、选课学生用。 */
    public List<User> findActiveByRole(Role role) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM `user` WHERE role = ? AND status = 'ACTIVE' ORDER BY id";
        List<User> list = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, role.name());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    public User findById(long id) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM `user` WHERE id = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /**
     * 用户管理列表：按角色、关键词（用户名或姓名）筛选，按 id 排序分页。
     * 顺带算课程数：教师是任教的课程，学生是选的课程。
     */
    public Page<User> findPage(Role role, String keyword, int page, int size) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (role != null) {
            where.append(" AND u.role = ?");
            params.add(role.name());
        }
        if (keyword != null && !keyword.isBlank()) {
            // MySQL 默认用反斜杠转义 LIKE 里的 % 和 _
            where.append(" AND (u.username LIKE ? OR u.real_name LIKE ?)");
            String like = "%" + keyword.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            params.add(like);
            params.add(like);
        }
        try (Connection conn = DbUtil.getConnection()) {
            long total;
            try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM `user` u" + where)) {
                bind(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    total = rs.getLong(1);
                }
            }
            String sql = "SELECT u." + COLUMNS.replace(", ", ", u.") + """
                    , CASE u.role
                        WHEN 'TEACHER' THEN (SELECT COUNT(*) FROM course c WHERE c.teacher_id = u.id)
                        WHEN 'STUDENT' THEN (SELECT COUNT(*) FROM course_student cs WHERE cs.student_id = u.id)
                        ELSE 0 END AS course_count
                    FROM `user` u""" + where + " ORDER BY u.id LIMIT ? OFFSET ?";
            List<Object> pageParams = new ArrayList<>(params);
            pageParams.add(size);
            pageParams.add((page - 1) * size);
            List<User> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                bind(ps, pageParams);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        User u = map(rs);
                        u.setCourseCount(rs.getInt("course_count"));
                        list.add(u);
                    }
                }
            }
            return new Page<>(list, total, page, size);
        }
    }

    /** 新建账号（用初始密码，首次登录要改），返回 id。用户名重复由唯一键拦下（调用方先查一次给出友好提示）。 */
    public long insert(User u) throws SQLException {
        String sql = "INSERT INTO `user` (username, password_hash, real_name, role, status, must_change_password)"
                + " VALUES (?, ?, ?, ?, 'ACTIVE', 1)";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, u.getUsername());
            ps.setString(2, u.getPasswordHash());
            ps.setString(3, u.getRealName());
            ps.setString(4, u.getRole().name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public int updateRealName(long id, String realName) throws SQLException {
        return update("UPDATE `user` SET real_name = ? WHERE id = ?", realName, id);
    }

    public int updateStatus(long id, UserStatus status) throws SQLException {
        return update("UPDATE `user` SET status = ? WHERE id = ?", status.name(), id);
    }

    /** mustChange：管理员重置为初始密码时为 true，用户自己改密码时为 false。 */
    public int updatePassword(long id, String passwordHash, boolean mustChange) throws SQLException {
        String sql = "UPDATE `user` SET password_hash = ?, must_change_password = ? WHERE id = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setBoolean(2, mustChange);
            ps.setLong(3, id);
            return ps.executeUpdate();
        }
    }

    private int update(String sql, Object value, long id) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, value);
            ps.setLong(2, id);
            return ps.executeUpdate();
        }
    }

    private static void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }

    private User map(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getLong("id"));
        u.setUsername(rs.getString("username"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setRealName(rs.getString("real_name"));
        u.setRole(Role.valueOf(rs.getString("role")));
        u.setStatus(UserStatus.valueOf(rs.getString("status")));
        u.setMustChangePassword(rs.getBoolean("must_change_password"));
        Timestamp createdAt = rs.getTimestamp("created_at");
        u.setCreatedAt(createdAt == null ? null : createdAt.toLocalDateTime());
        return u;
    }
}
