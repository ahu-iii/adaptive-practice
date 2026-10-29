package com.blaise.practice.dao;

import com.blaise.practice.model.Page;
import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionQuery;
import com.blaise.practice.model.QuestionSource;
import com.blaise.practice.model.QuestionStatus;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.util.DbUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 题目。教师端的查询、修改、删除都联表 course 并带上 c.teacher_id = ?，
 * 改 URL 里的 id 也碰不到别人课程的题（数据归属校验）。
 */
public class QuestionDao {

    private static final String COLUMNS = """
            q.id, q.course_id, q.kp_id, q.type, q.stem, q.options_json, q.answer, q.analysis,
            q.difficulty, q.status, q.source, q.created_by, q.created_at,
            c.name AS course_name,
            CASE WHEN p.id IS NULL THEN kp.name ELSE CONCAT(p.name, ' / ', kp.name) END AS kp_name
            """;

    private static final String FROM = """
             FROM question q
             JOIN course c ON c.id = q.course_id
             JOIN knowledge_point kp ON kp.id = q.kp_id
             LEFT JOIN knowledge_point p ON p.id = kp.parent_id
            """;

    public Page<Question> page(QuestionQuery query, long teacherId) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE c.teacher_id = ?");
        List<Object> params = new ArrayList<>();
        params.add(teacherId);
        if (query.getCourseId() != null) {
            where.append(" AND q.course_id = ?");
            params.add(query.getCourseId());
        }
        if (query.getKpId() != null) {
            // 一级知识点连同它的子知识点
            where.append(" AND (q.kp_id = ? OR kp.parent_id = ?)");
            params.add(query.getKpId());
            params.add(query.getKpId());
        }
        if (query.getType() != null) {
            where.append(" AND q.type = ?");
            params.add(query.getType().name());
        }
        if (query.getDifficulty() != null) {
            where.append(" AND q.difficulty = ?");
            params.add(query.getDifficulty());
        }
        if (query.getStatus() != null) {
            where.append(" AND q.status = ?");
            params.add(query.getStatus().name());
        }
        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            // MySQL 默认用反斜杠转义 LIKE 里的 % 和 _
            where.append(" AND q.stem LIKE ?");
            params.add("%" + escapeLike(query.getKeyword().trim()) + "%");
        }

        try (Connection conn = DbUtil.getConnection()) {
            long total;
            try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*)" + FROM + where)) {
                bind(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    total = rs.getLong(1);
                }
            }
            int size = QuestionQuery.PAGE_SIZE;
            int lastPage = total == 0 ? 1 : (int) ((total + size - 1) / size);
            int page = Math.min(query.getPage(), lastPage);

            List<Question> items = new ArrayList<>();
            String sql = "SELECT " + COLUMNS + FROM + where + " ORDER BY q.id DESC LIMIT ? OFFSET ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                List<Object> pageParams = new ArrayList<>(params);
                pageParams.add(size);
                pageParams.add((page - 1) * size);
                bind(ps, pageParams);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        items.add(map(rs));
                    }
                }
            }
            return new Page<>(items, total, page, size);
        }
    }

    public Question findOwned(long id, long teacherId) throws SQLException {
        String sql = "SELECT " + COLUMNS + FROM + " WHERE q.id = ? AND c.teacher_id = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    // ---------- 专项练习（M6，学生端；调用方先确认学生选了这门课） ----------

    /**
     * 题目在某个已发布、还没截止的练习里：和错题本的 locked 同一条规则（{@code WrongItemDao}），
     * 这样的题不能拿来练，否则学生能提前看到答案。第一个 ? 是“现在”。
     */
    private static final String IN_OPEN_PRACTICE = """
            EXISTS (SELECT 1 FROM practice_question pq JOIN practice pr ON pr.id = pq.practice_id
                    WHERE pq.question_id = q.id AND pr.status = 'PUBLISHED' AND pr.end_at > ?)
            """;

    /** 能拿来做专项练习的题：已启用、客观题（简答题没法自动判）、不在没截止的练习里。 */
    private static final String DRILLABLE = " AND q.status = 'ENABLED' AND q.type <> 'SHORT' AND NOT " + IN_OPEN_PRACTICE;

    /** 学生端按 id 取题（不校验教师归属）；专项练习只会拿自己会话里抽到的题来查。 */
    public Question findById(long id) throws SQLException {
        String sql = "SELECT " + COLUMNS + FROM + " WHERE q.id = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** 这道题现在还能不能练（答题前、看结果前再查一次：老师可能刚好发布了含这道题的练习）。 */
    public boolean isDrillable(long id, LocalDateTime now) throws SQLException {
        String sql = "SELECT 1 FROM question q WHERE q.id = ?" + DRILLABLE;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setObject(2, now);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** 题目在没截止的练习里：专项练习的结果页据此决定能不能显示答案。 */
    public boolean isInOpenPractice(long id, LocalDateTime now) throws SQLException {
        String sql = "SELECT 1 FROM question q WHERE q.id = ? AND " + IN_OPEN_PRACTICE;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setObject(2, now);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** 一个知识点（一级知识点连同子知识点）下能练的题：questionId → 难度。 */
    public Map<Long, Integer> findDrillable(long courseId, long kpId, LocalDateTime now) throws SQLException {
        String sql = "SELECT q.id, q.difficulty FROM question q JOIN knowledge_point kp ON kp.id = q.kp_id"
                + " WHERE q.course_id = ? AND (q.kp_id = ? OR kp.parent_id = ?)" + DRILLABLE + " ORDER BY q.id";
        Map<Long, Integer> result = new LinkedHashMap<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            ps.setLong(2, kpId);
            ps.setLong(3, kpId);
            ps.setObject(4, now);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getLong(1), rs.getInt(2));
                }
            }
        }
        return result;
    }

    /** 掌握度页用：每个知识点直接挂着几道能练的题（一级知识点的合计由调用方加上子知识点）。 */
    public Map<Long, Integer> countDrillableByKp(long courseId, LocalDateTime now) throws SQLException {
        String sql = "SELECT q.kp_id, COUNT(*) FROM question q WHERE q.course_id = ?" + DRILLABLE + " GROUP BY q.kp_id";
        Map<Long, Integer> counts = new HashMap<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            ps.setObject(2, now);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    counts.put(rs.getLong(1), rs.getInt(2));
                }
            }
        }
        return counts;
    }

    public long insert(Question q) throws SQLException {
        String sql = """
                INSERT INTO question (course_id, kp_id, type, stem, options_json, answer, analysis,
                                      difficulty, status, source, created_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, q.getCourseId());
            ps.setLong(2, q.getKpId());
            ps.setString(3, q.getType().name());
            ps.setString(4, q.getStem());
            setNullableString(ps, 5, q.getOptionsJson());
            ps.setString(6, q.getAnswer());
            setNullableString(ps, 7, q.getAnalysis());
            ps.setInt(8, q.getDifficulty());
            ps.setString(9, q.getStatus().name());
            ps.setString(10, q.getSource().name());
            ps.setLong(11, q.getCreatedBy());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    /** 课程不允许改；状态和来源走各自的流程，这里不动。 */
    public int updateOwned(Question q, long teacherId) throws SQLException {
        String sql = """
                UPDATE question q JOIN course c ON c.id = q.course_id
                SET q.kp_id = ?, q.type = ?, q.stem = ?, q.options_json = ?, q.answer = ?,
                    q.analysis = ?, q.difficulty = ?
                WHERE q.id = ? AND c.teacher_id = ?
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, q.getKpId());
            ps.setString(2, q.getType().name());
            ps.setString(3, q.getStem());
            setNullableString(ps, 4, q.getOptionsJson());
            ps.setString(5, q.getAnswer());
            setNullableString(ps, 6, q.getAnalysis());
            ps.setInt(7, q.getDifficulty());
            ps.setLong(8, q.getId());
            ps.setLong(9, teacherId);
            return ps.executeUpdate();
        }
    }

    /** 带原状态条件更新：两个标签页同时操作时，只有一个会成功。 */
    public int updateStatusOwned(long id, long teacherId, QuestionStatus from, QuestionStatus to) throws SQLException {
        String sql = """
                UPDATE question q JOIN course c ON c.id = q.course_id
                SET q.status = ?
                WHERE q.id = ? AND c.teacher_id = ? AND q.status = ?
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, to.name());
            ps.setLong(2, id);
            ps.setLong(3, teacherId);
            ps.setString(4, from.name());
            return ps.executeUpdate();
        }
    }

    /** 只删没被练习引用过的题；引用检查和删除写在同一条语句里。 */
    public int deleteOwnedIfUnreferenced(long id, long teacherId) throws SQLException {
        String sql = """
                DELETE q FROM question q JOIN course c ON c.id = q.course_id
                WHERE q.id = ? AND c.teacher_id = ?
                  AND NOT EXISTS (SELECT 1 FROM practice_question pq WHERE pq.question_id = q.id)
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, teacherId);
            return ps.executeUpdate();
        }
    }

    public boolean isReferenced(long id) throws SQLException {
        String sql = "SELECT EXISTS (SELECT 1 FROM practice_question WHERE question_id = ?)";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBoolean(1);
            }
        }
    }

    /** AI 出题采纳率：一名教师任教课程里 AI 生成的题，各状态有几道（已停用的也是审核通过过的）。 */
    public Map<QuestionStatus, Integer> countAiByStatus(long teacherId) throws SQLException {
        String sql = """
                SELECT q.status, COUNT(*) FROM question q JOIN course c ON c.id = q.course_id
                WHERE c.teacher_id = ? AND q.source = 'AI'
                GROUP BY q.status
                """;
        Map<QuestionStatus, Integer> counts = new EnumMap<>(QuestionStatus.class);
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    counts.put(QuestionStatus.valueOf(rs.getString(1)), rs.getInt(2));
                }
            }
        }
        return counts;
    }

    /** 课程里已有题目的“题型 + 题干”，Excel 导入判重用，见 {@link #dedupKey}。 */
    public Set<String> findDedupKeys(long courseId) throws SQLException {
        Set<String> keys = new HashSet<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT type, stem FROM question WHERE course_id = ?")) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    keys.add(dedupKey(QuestionType.valueOf(rs.getString("type")), rs.getString("stem")));
                }
            }
        }
        return keys;
    }

    /** 题型相同、题干去掉空白后相同，就算重复题。 */
    public static String dedupKey(QuestionType type, String stem) {
        return type.name() + ":" + (stem == null ? "" : stem.replaceAll("\\s+", ""));
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }

    private static void setNullableString(PreparedStatement ps, int index, String value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.VARCHAR);
        } else {
            ps.setString(index, value);
        }
    }

    private Question map(ResultSet rs) throws SQLException {
        Question q = new Question();
        q.setId(rs.getLong("id"));
        q.setCourseId(rs.getLong("course_id"));
        q.setKpId(rs.getLong("kp_id"));
        q.setType(QuestionType.valueOf(rs.getString("type")));
        q.setStem(rs.getString("stem"));
        q.setOptionsJson(rs.getString("options_json"));
        q.setAnswer(rs.getString("answer"));
        q.setAnalysis(rs.getString("analysis"));
        q.setDifficulty(rs.getInt("difficulty"));
        q.setStatus(QuestionStatus.valueOf(rs.getString("status")));
        q.setSource(QuestionSource.valueOf(rs.getString("source")));
        q.setCreatedBy(rs.getLong("created_by"));
        Timestamp createdAt = rs.getTimestamp("created_at");
        q.setCreatedAt(createdAt == null ? null : createdAt.toLocalDateTime());
        q.setCourseName(rs.getString("course_name"));
        q.setKpName(rs.getString("kp_name"));
        return q;
    }
}
