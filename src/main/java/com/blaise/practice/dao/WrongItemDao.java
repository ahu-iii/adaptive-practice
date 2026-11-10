package com.blaise.practice.dao;

import com.blaise.practice.model.AiStatus;
import com.blaise.practice.model.ErrorType;
import com.blaise.practice.model.Page;
import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.model.WrongItem;
import com.blaise.practice.model.WrongItemStatus;
import com.blaise.practice.service.ReviewSchedule;
import com.blaise.practice.util.DbUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 错题本（wrong_item），唯一键 (student_id, question_id)：同一道题反复做错只有一条，累加错误次数。
 * 所有查询、修改都带 student_id（当前学生取自 Session），学生只能读写自己的错题。时间由 Java 传入（见 PracticeDao 的说明）。
 * 题目内容联表取题库里的当前内容；locked 见 {@link WrongItem}。
 */
public class WrongItemDao {

    /**
     * 做错的题收进错题本（spec §3.4）：第一次做错插入，复习中、第 1 阶段；
     * 已经在错题本里（复习中或已掌握）的，错误次数 +1，阶段重置为 1、连续答对清零，重新按第 1 阶段安排复习。
     * 错因分析（ai_*）是按题缓存的，再次做错不清掉、不重新分析（spec §5“同一题不重复调用”）；
     * 还没分析过或上次分析失败的，analyze 为 true 时标为排队中，事务提交后由 AiTaskQueue 处理。
     *
     * @param nextReviewAt 第 1 阶段的复习时间（{@code ReviewSchedule#nextReviewAt}）
     * @param analyze      要不要自动做错因分析（AI_ENABLED 且 AI_AUTO_ANALYZE）
     */
    public void recordWrong(long studentId, long courseId, Collection<Long> questionIds,
                            LocalDateTime nextReviewAt, LocalDateTime now, boolean analyze) throws SQLException {
        if (questionIds.isEmpty()) {
            return;
        }
        String sql = """
                INSERT INTO wrong_item (student_id, question_id, course_id, wrong_count, status, review_stage,
                                        correct_streak, next_review_at, last_wrong_at, ai_status)
                VALUES (?, ?, ?, 1, 'REVIEWING', 1, 0, ?, ?, ?)
                ON DUPLICATE KEY UPDATE wrong_count = wrong_count + 1, status = 'REVIEWING', review_stage = 1,
                                        correct_streak = 0, next_review_at = ?, last_wrong_at = ?,
                                        ai_status = CASE WHEN ? AND ai_status IN ('NONE', 'FAILED') THEN 'PENDING' ELSE ai_status END
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (long questionId : questionIds) {
                ps.setLong(1, studentId);
                ps.setLong(2, questionId);
                ps.setLong(3, courseId);
                ps.setObject(4, nextReviewAt);
                ps.setObject(5, now);
                ps.setString(6, analyze ? "PENDING" : "NONE");
                ps.setObject(7, nextReviewAt);
                ps.setObject(8, now);
                ps.setBoolean(9, analyze);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * 第一个 ? 是“现在”：这道题在某个已发布、还没截止的练习里就是 locked。
     * 不限于这名学生作答过的练习——同课程的同学可能还在做，或者这道题被组进了还没开始的练习。
     */
    private static final String SELECT = """
            SELECT w.id, w.student_id, w.question_id, w.course_id, c.name AS course_name, w.wrong_count, w.status,
                   w.review_stage, w.correct_streak, w.next_review_at, w.last_wrong_at,
                   w.ai_status, w.ai_error_type, w.ai_analysis,
                   q.type, q.stem, q.options_json, q.answer, q.analysis, q.kp_id, q.difficulty,
                   CASE WHEN pk.id IS NULL THEN kp.name ELSE CONCAT(pk.name, ' / ', kp.name) END AS kp_name,
                   EXISTS (SELECT 1 FROM practice_question pq JOIN practice p ON p.id = pq.practice_id
                           WHERE pq.question_id = w.question_id AND p.status = 'PUBLISHED' AND p.end_at > ?) AS locked
            FROM wrong_item w
            JOIN question q ON q.id = w.question_id
            JOIN course c ON c.id = w.course_id
            JOIN knowledge_point kp ON kp.id = q.kp_id
            LEFT JOIN knowledge_point pk ON pk.id = kp.parent_id
            """;

    /**
     * 错题本列表：复习中的在前，最近做错的在前。选一级知识点时连同它的子知识点（和题库筛选一致）；
     * errorType 按 AI 分析出的错因筛选（spec §9）。
     */
    public Page<WrongItem> findByStudent(long studentId, Long courseId, Long kpId, WrongItemStatus status,
                                         ErrorType errorType, int page, int size, LocalDateTime now) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE w.student_id = ?");
        List<Object> params = new ArrayList<>(List.of(studentId));
        if (courseId != null) {
            where.append(" AND w.course_id = ?");
            params.add(courseId);
        }
        if (kpId != null) {
            where.append(" AND (q.kp_id = ? OR kp.parent_id = ?)");
            params.add(kpId);
            params.add(kpId);
        }
        if (status != null) {
            where.append(" AND w.status = ?");
            params.add(status.name());
        }
        if (errorType != null) {
            where.append(" AND w.ai_status = 'DONE' AND w.ai_error_type = ?");
            params.add(errorType.name());
        }
        long total;
        String countSql = """
                SELECT COUNT(*) FROM wrong_item w JOIN question q ON q.id = w.question_id
                JOIN knowledge_point kp ON kp.id = q.kp_id
                """ + where;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(countSql)) {
            bind(ps, 1, params);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                total = rs.getLong(1);
            }
        }
        String sql = SELECT + where + " ORDER BY w.status = 'REVIEWING' DESC, w.last_wrong_at DESC, w.id DESC LIMIT ? OFFSET ?";
        List<WrongItem> items = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, now);
            int i = bind(ps, 2, params);
            ps.setInt(i, size);
            ps.setLong(i + 1, (long) (page - 1) * size);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(map(rs));
                }
            }
        }
        return new Page<>(items, total, page, size);
    }

    /** 今日复习：复习中、到期（next_review_at ≤ 现在）的错题，先到期的先复习；locked 的也查出来，由调用方分开处理。 */
    public List<WrongItem> findDue(long studentId, LocalDateTime now) throws SQLException {
        String sql = SELECT + """
                 WHERE w.student_id = ? AND w.status = 'REVIEWING' AND w.next_review_at <= ?
                 ORDER BY w.next_review_at, w.id
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, now);
            ps.setLong(2, studentId);
            ps.setObject(3, now);
            List<WrongItem> items = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(map(rs));
                }
            }
            return items;
        }
    }

    /** 还没到期的复习里最早的一次，“今天的复习做完了”时告诉学生下次是哪天；没有返回 null。 */
    public LocalDateTime findNextReviewAt(long studentId, LocalDateTime now) throws SQLException {
        String sql = "SELECT MIN(next_review_at) FROM wrong_item WHERE student_id = ? AND status = 'REVIEWING' AND next_review_at > ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setObject(2, now);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getObject(1, LocalDateTime.class);
            }
        }
    }

    /** 数据归属校验：只查得到自己的错题；不存在返回 null。 */
    public WrongItem findOwned(long id, long studentId, LocalDateTime now) throws SQLException {
        return findOne(SELECT + " WHERE w.id = ? AND w.student_id = ?", id, studentId, now);
    }

    /**
     * 提交复习答案前在事务里锁住这条错题（FOR UPDATE OF w，只锁 wrong_item）。
     * 双击、两个标签页同时提交同一题时排队执行，后一个看到已经不是到期状态。
     */
    public WrongItem lockOwned(long id, long studentId, LocalDateTime now) throws SQLException {
        return findOne(SELECT + " WHERE w.id = ? AND w.student_id = ? FOR UPDATE OF w", id, studentId, now);
    }

    /**
     * 复习后写回进度。答错时同时把错误次数 +1、更新最后做错时间（spec §3.4：复习答错，错误次数 +1）。
     */
    public void updateProgress(long id, ReviewSchedule.Progress p, boolean wrong, LocalDateTime now) throws SQLException {
        String sql = """
                UPDATE wrong_item SET status = ?, review_stage = ?, correct_streak = ?, next_review_at = ?,
                                      wrong_count = wrong_count + ?, last_wrong_at = CASE WHEN ? THEN ? ELSE last_wrong_at END
                WHERE id = ?
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, (p.mastered() ? WrongItemStatus.MASTERED : WrongItemStatus.REVIEWING).name());
            ps.setInt(2, p.stage());
            ps.setInt(3, p.streak());
            ps.setObject(4, p.nextReviewAt());
            ps.setInt(5, wrong ? 1 : 0);
            ps.setBoolean(6, wrong);
            ps.setObject(7, now);
            ps.setLong(8, id);
            ps.executeUpdate();
        }
    }

    /** 学生手动“我已掌握”：只对自己复习中的错题有效，影响 0 行说明不是自己的或已经掌握了。 */
    public int markMastered(long id, long studentId) throws SQLException {
        String sql = """
                UPDATE wrong_item SET status = 'MASTERED', next_review_at = NULL
                WHERE id = ? AND student_id = ? AND status = 'REVIEWING'
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, studentId);
            return ps.executeUpdate();
        }
    }

    /** 掌握度用：一门课里每个知识点（题目直接挂的那个）还在复习中的错题数，kpId → 数量。 */
    public Map<Long, Integer> countReviewingByKp(long studentId, long courseId) throws SQLException {
        String sql = """
                SELECT q.kp_id, COUNT(*) FROM wrong_item w JOIN question q ON q.id = w.question_id
                WHERE w.student_id = ? AND w.course_id = ? AND w.status = 'REVIEWING'
                GROUP BY q.kp_id
                """;
        Map<Long, Integer> counts = new HashMap<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    counts.put(rs.getLong(1), rs.getInt(2));
                }
            }
        }
        return counts;
    }

    /** 专项练习用：这名学生在这门课错过的题（错题本里的题，复习中和已掌握都算）。 */
    public Set<Long> findQuestionIds(long studentId, long courseId) throws SQLException {
        String sql = "SELECT question_id FROM wrong_item WHERE student_id = ? AND course_id = ?";
        Set<Long> ids = new HashSet<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
        }
        return ids;
    }

    // ---------- 错因分析（M5） ----------

    /** 排队中的错因分析，先收录的先分析。 */
    public List<Long> findAiPending(int limit) throws SQLException {
        String sql = "SELECT id FROM wrong_item WHERE ai_status = 'PENDING' ORDER BY id LIMIT ?";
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

    /** AI 任务线程池用：按 id 取错题和题目内容，不限学生（任务本身来自数据库里的排队记录）。不存在返回 null。 */
    public WrongItem findForAnalysis(long id, LocalDateTime now) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT + " WHERE w.id = ?")) {
            ps.setObject(1, now);
            ps.setLong(2, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /**
     * 写回错因分析结果（失败时 errorType、analysis 为 null、状态 FAILED）。
     * 带 ai_status = 'PENDING' 条件，同一条被处理两次也只写一次。
     */
    public int writeAnalysis(long id, AiStatus status, ErrorType errorType, String analysisJson) throws SQLException {
        String sql = "UPDATE wrong_item SET ai_status = ?, ai_error_type = ?, ai_analysis = ? WHERE id = ? AND ai_status = 'PENDING'";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setString(2, errorType == null ? null : errorType.name());
            ps.setString(3, analysisJson);
            ps.setLong(4, id);
            return ps.executeUpdate();
        }
    }

    /** 学生点“分析错因”：只对自己的、还没分析过或上次失败的错题有效，影响 0 行说明已经在分析或分析过了。 */
    public int requestAnalysis(long id, long studentId) throws SQLException {
        String sql = """
                UPDATE wrong_item SET ai_status = 'PENDING'
                WHERE id = ? AND student_id = ? AND ai_status IN ('NONE', 'FAILED')
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, studentId);
            return ps.executeUpdate();
        }
    }

    /**
     * 错因分析用：这名学生这道题最近一次答错时写的答案（见 {@link #findLatestWrongAnswers}）；
     * 没作答（或点了“不会”）为 null。一次也找不到时也返回 null。
     */
    public String findLatestWrongAnswer(long studentId, long questionId) throws SQLException {
        LastWrong last = findLatestWrongAnswers(studentId, List.of(questionId)).get(questionId);
        return last == null ? null : last.answer();
    }

    /**
     * 这名学生最近一次答错时写的答案，questionId → 记录。答错的来源有三处，取最晚的一次：
     * 练习交卷（answer_record，没作答的题也有一行、answer 为空）、今日复习（review_log）、专项练习（drill_record）。
     * 一次也找不到的题不在结果里（升级前的旧数据可能这样）。
     */
    public Map<Long, LastWrong> findLatestWrongAnswers(long studentId, Collection<Long> questionIds) throws SQLException {
        Map<Long, LastWrong> result = new HashMap<>();
        if (questionIds.isEmpty()) {
            return result;
        }
        String in = String.join(",", java.util.Collections.nCopies(questionIds.size(), "?"));
        String sql = """
                SELECT question_id, answer, at, source, practice_title FROM (
                    SELECT e.*, ROW_NUMBER() OVER (PARTITION BY question_id ORDER BY at DESC, prio) AS rn FROM (
                        SELECT ar.question_id, ar.answer, s.submitted_at AS at, 'PRACTICE' AS source, p.title AS practice_title, 1 AS prio
                        FROM answer_record ar
                        JOIN submission s ON s.id = ar.submission_id
                        JOIN practice p ON p.id = s.practice_id
                        WHERE s.student_id = ? AND ar.is_correct = 0 AND ar.question_id IN (%1$s)
                        UNION ALL
                        SELECT w.question_id, r.answer, r.created_at, 'REVIEW', NULL, 2
                        FROM review_log r
                        JOIN wrong_item w ON w.id = r.wrong_item_id
                        WHERE w.student_id = ? AND r.is_correct = 0 AND w.question_id IN (%1$s)
                        UNION ALL
                        SELECT d.question_id, d.answer, d.created_at, 'DRILL', NULL, 3
                        FROM drill_record d
                        WHERE d.student_id = ? AND d.is_correct = 0 AND d.question_id IN (%1$s)
                    ) e
                ) t WHERE rn = 1
                """.formatted(in);
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int i = 1;
            for (int part = 0; part < 3; part++) {
                ps.setLong(i++, studentId);
                for (long qid : questionIds) {
                    ps.setLong(i++, qid);
                }
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getLong("question_id"), new LastWrong(rs.getString("answer"),
                            rs.getObject("at", LocalDateTime.class), rs.getString("source"), rs.getString("practice_title")));
                }
            }
        }
        return result;
    }

    /**
     * 最近一次答错。answer 为空表示没作答或点了“不会”。
     *
     * @param source        PRACTICE / REVIEW / DRILL
     * @param practiceTitle source 为 PRACTICE 时是练习标题
     */
    public record LastWrong(String answer, LocalDateTime at, String source, String practiceTitle) {
    }

    private WrongItem findOne(String sql, long id, long studentId, LocalDateTime now) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, now);
            ps.setLong(2, id);
            ps.setLong(3, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    private static int bind(PreparedStatement ps, int from, List<Object> params) throws SQLException {
        int i = from;
        for (Object p : params) {
            ps.setObject(i++, p);
        }
        return i;
    }

    private WrongItem map(ResultSet rs) throws SQLException {
        Question q = new Question();
        q.setId(rs.getLong("question_id"));
        q.setCourseId(rs.getLong("course_id"));
        q.setKpId(rs.getLong("kp_id"));
        q.setType(QuestionType.valueOf(rs.getString("type")));
        q.setStem(rs.getString("stem"));
        q.setOptionsJson(rs.getString("options_json"));
        q.setAnswer(rs.getString("answer"));
        q.setAnalysis(rs.getString("analysis"));
        q.setDifficulty(rs.getInt("difficulty"));
        q.setKpName(rs.getString("kp_name"));

        WrongItem w = new WrongItem();
        w.setId(rs.getLong("id"));
        w.setStudentId(rs.getLong("student_id"));
        w.setQuestionId(rs.getLong("question_id"));
        w.setCourseId(rs.getLong("course_id"));
        w.setCourseName(rs.getString("course_name"));
        w.setWrongCount(rs.getInt("wrong_count"));
        w.setStatus(WrongItemStatus.valueOf(rs.getString("status")));
        w.setReviewStage(rs.getInt("review_stage"));
        w.setCorrectStreak(rs.getInt("correct_streak"));
        w.setNextReviewAt(rs.getObject("next_review_at", LocalDateTime.class));
        w.setLastWrongAt(rs.getObject("last_wrong_at", LocalDateTime.class));
        w.setLocked(rs.getBoolean("locked"));
        w.setAiStatus(AiStatus.valueOf(rs.getString("ai_status")));
        w.setAiErrorType(rs.getString("ai_error_type") == null ? null : ErrorType.valueOf(rs.getString("ai_error_type")));
        w.setAiAnalysisJson(rs.getString("ai_analysis"));
        w.setQuestion(q);
        return w;
    }
}
