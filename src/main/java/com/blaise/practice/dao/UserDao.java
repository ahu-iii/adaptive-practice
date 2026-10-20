package com.blaise.practice.dao;

import com.blaise.practice.model.Role;
import com.blaise.practice.model.User;
import com.blaise.practice.model.UserStatus;
import com.blaise.practice.util.DbUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class UserDao {

    private static final String COLUMNS =
            "id, username, password_hash, real_name, role, status, created_at";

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

    private User map(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getLong("id"));
        u.setUsername(rs.getString("username"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setRealName(rs.getString("real_name"));
        u.setRole(Role.valueOf(rs.getString("role")));
        u.setStatus(UserStatus.valueOf(rs.getString("status")));
        Timestamp createdAt = rs.getTimestamp("created_at");
        u.setCreatedAt(createdAt == null ? null : createdAt.toLocalDateTime());
        return u;
    }
}
