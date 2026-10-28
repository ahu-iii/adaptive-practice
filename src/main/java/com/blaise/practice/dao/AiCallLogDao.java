package com.blaise.practice.dao;

import com.blaise.practice.ai.AiFeature;
import com.blaise.practice.util.DbUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * AI 调用日志（ai_call_log）：每次调用一行，成功失败都记。用来算每日额度、统计成本和失败原因。
 * 时间由 Java 传入（见 PracticeDao 的说明）。
 */
public class AiCallLogDao {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");

    public void insert(Entry e) throws SQLException {
        String sql = """
                INSERT INTO ai_call_log (user_id, feature, model, prompt_version, input_tokens, output_tokens,
                                         latency_ms, status, error_msg, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (e.userId() == null) {
                ps.setNull(1, Types.BIGINT);
            } else {
                ps.setLong(1, e.userId());
            }
            ps.setString(2, e.feature().name());
            ps.setString(3, e.model());
            ps.setString(4, e.promptVersion());
            ps.setObject(5, e.inputTokens(), Types.INTEGER);
            ps.setObject(6, e.outputTokens(), Types.INTEGER);
            ps.setInt(7, (int) e.latencyMs());
            ps.setString(8, e.success() ? "SUCCESS" : "FAILED");
            ps.setString(9, e.errorMsg() == null ? null
                    : e.errorMsg().length() <= 1000 ? e.errorMsg() : e.errorMsg().substring(0, 1000));
            ps.setObject(10, e.createdAt());
            ps.executeUpdate();
        }
    }

    /** 额度：某人从 since（今天 0 点）起的调用次数，失败的也算——失败同样消耗了模型接口。 */
    public int countSince(long userId, LocalDateTime since) throws SQLException {
        String sql = "SELECT COUNT(*) FROM ai_call_log WHERE user_id = ? AND created_at >= ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setObject(2, since);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** 统计页：from 起按功能汇总。 */
    public List<FeatureStat> statsByFeature(LocalDateTime from) throws SQLException {
        String sql = """
                SELECT feature, COUNT(*) AS calls, SUM(status = 'SUCCESS') AS ok,
                       COALESCE(SUM(input_tokens), 0) AS tin, COALESCE(SUM(output_tokens), 0) AS tout,
                       COALESCE(ROUND(AVG(CASE WHEN status = 'SUCCESS' THEN latency_ms END)), 0) AS latency
                FROM ai_call_log WHERE created_at >= ?
                GROUP BY feature ORDER BY feature
                """;
        List<FeatureStat> list = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, from);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new FeatureStat(AiFeature.parse(rs.getString("feature")), rs.getString("feature"),
                            rs.getInt("calls"), rs.getInt("ok"), rs.getLong("tin"), rs.getLong("tout"), rs.getLong("latency")));
                }
            }
        }
        return list;
    }

    /** 统计页：from 起调用最多的用户（系统触发的不算）。 */
    public List<UserStat> topUsers(LocalDateTime from, int limit) throws SQLException {
        String sql = """
                SELECT u.username, u.real_name, u.role, COUNT(*) AS calls
                FROM ai_call_log l JOIN `user` u ON u.id = l.user_id
                WHERE l.created_at >= ?
                GROUP BY u.id, u.username, u.real_name, u.role ORDER BY calls DESC, u.id LIMIT ?
                """;
        List<UserStat> list = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, from);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new UserStat(rs.getString("username"), rs.getString("real_name"), rs.getString("role"), rs.getInt("calls")));
                }
            }
        }
        return list;
    }

    /** 统计页：最近的失败记录。 */
    public List<Failure> recentFailures(int limit) throws SQLException {
        String sql = """
                SELECT feature, model, prompt_version, error_msg, created_at FROM ai_call_log
                WHERE status = 'FAILED' ORDER BY id DESC LIMIT ?
                """;
        List<Failure> list = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Failure(AiFeature.parse(rs.getString("feature")), rs.getString("feature"), rs.getString("model"),
                            rs.getString("prompt_version"), rs.getString("error_msg"), rs.getObject("created_at", LocalDateTime.class)));
                }
            }
        }
        return list;
    }

    /** 要写入的一条日志。userId 为空表示系统自动触发（交卷后的判分建议、错因分析）。 */
    public record Entry(Long userId, AiFeature feature, String model, String promptVersion, Integer inputTokens,
                        Integer outputTokens, long latencyMs, boolean success, String errorMsg, LocalDateTime createdAt) {
    }

    public record FeatureStat(AiFeature feature, String featureName, int calls, int ok, long inputTokens,
                              long outputTokens, long avgLatencyMs) {
        public String getLabel() {
            return feature == null ? featureName : feature.getLabel();
        }

        public int getCalls() {
            return calls;
        }

        public int getOk() {
            return ok;
        }

        public int getFailed() {
            return calls - ok;
        }

        public long getInputTokens() {
            return inputTokens;
        }

        public long getOutputTokens() {
            return outputTokens;
        }

        public long getAvgLatencyMs() {
            return avgLatencyMs;
        }
    }

    public record UserStat(String username, String realName, String role, int calls) {
        public String getUsername() {
            return username;
        }

        public String getRealName() {
            return realName;
        }

        public String getRoleLabel() {
            return switch (role) {
                case "ADMIN" -> "管理员";
                case "TEACHER" -> "教师";
                default -> "学生";
            };
        }

        public int getCalls() {
            return calls;
        }
    }

    public record Failure(AiFeature feature, String featureName, String model, String promptVersion, String errorMsg,
                          LocalDateTime createdAt) {
        public String getLabel() {
            return feature == null ? featureName : feature.getLabel();
        }

        public String getModel() {
            return model;
        }

        public String getPromptVersion() {
            return promptVersion;
        }

        public String getErrorMsg() {
            return errorMsg;
        }

        public String getCreatedAtText() {
            return createdAt == null ? "" : createdAt.format(TIME);
        }
    }
}
