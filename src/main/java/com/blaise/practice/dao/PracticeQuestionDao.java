package com.blaise.practice.dao;

import com.blaise.practice.model.PracticeQuestion;
import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionSnapshot;
import com.blaise.practice.model.QuestionStatus;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.model.RandomQuota;
import com.blaise.practice.util.DbUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 试卷题目（practice_question）。主键是 (practice_id, seq)，seq 从 1 连续编号。
 * 这里不做归属校验：调用方（PracticeService）已经在同一个事务里用 PracticeDao.lockOwned 锁住并校验过练习。
 */
public class PracticeQuestionDao {

    /**
     * 试卷里的题，按题号排。已发布的用快照；草稿没有快照，联表取题库里的当前内容。
     */
    public List<PracticeQuestion> findByPractice(long practiceId) throws SQLException {
        String sql = """
                SELECT pq.practice_id, pq.seq, pq.question_id, pq.score, pq.snapshot_json,
                       q.course_id, q.kp_id, q.type, q.stem, q.options_json, q.answer, q.analysis,
                       q.difficulty, q.status,
                       CASE WHEN p.id IS NULL THEN kp.name ELSE CONCAT(p.name, ' / ', kp.name) END AS kp_name
                FROM practice_question pq
                JOIN question q ON q.id = pq.question_id
                JOIN knowledge_point kp ON kp.id = q.kp_id
                LEFT JOIN knowledge_point p ON p.id = kp.parent_id
                WHERE pq.practice_id = ?
                ORDER BY pq.seq
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, practiceId);
            List<PracticeQuestion> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
            return list;
        }
    }

    public Set<Long> findQuestionIds(long practiceId) throws SQLException {
        Set<Long> ids = new HashSet<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT question_id FROM practice_question WHERE practice_id = ?")) {
            ps.setLong(1, practiceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
        }
        return ids;
    }

    public int maxSeq(long practiceId) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COALESCE(MAX(seq), 0) FROM practice_question WHERE practice_id = ?")) {
            ps.setLong(1, practiceId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /**
     * 加一道题。只加本课程里已启用的题（条件写在 SELECT 里），不符合时影响 0 行；
     * 分值按题型取默认值（{@code PracticeRules.DEFAULT_SCORES}）。
     */
    public int insertIfEnabled(long practiceId, int seq, long questionId, long courseId,
                               Map<QuestionType, BigDecimal> typeScores) throws SQLException {
        String sql = """
                INSERT INTO practice_question (practice_id, seq, question_id, score)
                SELECT ?, ?, q.id,
                       CASE q.type WHEN 'SINGLE' THEN ? WHEN 'MULTIPLE' THEN ? WHEN 'JUDGE' THEN ?
                                   WHEN 'BLANK' THEN ? ELSE ? END
                FROM question q
                WHERE q.id = ? AND q.course_id = ? AND q.status = 'ENABLED'
                """;
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, practiceId);
            ps.setInt(2, seq);
            ps.setBigDecimal(3, typeScores.get(QuestionType.SINGLE));
            ps.setBigDecimal(4, typeScores.get(QuestionType.MULTIPLE));
            ps.setBigDecimal(5, typeScores.get(QuestionType.JUDGE));
            ps.setBigDecimal(6, typeScores.get(QuestionType.BLANK));
            ps.setBigDecimal(7, typeScores.get(QuestionType.SHORT));
            ps.setLong(8, questionId);
            ps.setLong(9, courseId);
            return ps.executeUpdate();
        }
    }

    public int updateScore(long practiceId, int seq, BigDecimal score) throws SQLException {
        String sql = "UPDATE practice_question SET score = ? WHERE practice_id = ? AND seq = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, score);
            ps.setLong(2, practiceId);
            ps.setInt(3, seq);
            return ps.executeUpdate();
        }
    }

    /** 删掉第 seq 题，后面的题号依次前移，保持 1..n 连续。 */
    public int remove(long practiceId, int seq) throws SQLException {
        int removed;
        try (Connection conn = DbUtil.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM practice_question WHERE practice_id = ? AND seq = ?")) {
                ps.setLong(1, practiceId);
                ps.setInt(2, seq);
                removed = ps.executeUpdate();
            }
            if (removed > 0) {
                // ORDER BY seq：从小到大逐行改，中途不会和主键 (practice_id, seq) 冲突
                String shift = "UPDATE practice_question SET seq = seq - 1 WHERE practice_id = ? AND seq > ? ORDER BY seq";
                try (PreparedStatement ps = conn.prepareStatement(shift)) {
                    ps.setLong(1, practiceId);
                    ps.setInt(2, seq);
                    ps.executeUpdate();
                }
            }
        }
        return removed;
    }

    /** 交换两道题的题号。中间借用 0 号（正常题号从 1 开始），避免主键冲突。 */
    public void swap(long practiceId, int a, int b) throws SQLException {
        String sql = "UPDATE practice_question SET seq = ? WHERE practice_id = ? AND seq = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int[][] steps = {{0, a}, {a, b}, {b, 0}};
            for (int[] step : steps) {
                ps.setInt(1, step[0]);
                ps.setLong(2, practiceId);
                ps.setInt(3, step[1]);
                ps.executeUpdate();
            }
        }
    }

    public void writeSnapshot(long practiceId, int seq, String json) throws SQLException {
        String sql = "UPDATE practice_question SET snapshot_json = ? WHERE practice_id = ? AND seq = ?";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, json);
            ps.setLong(2, practiceId);
            ps.setInt(3, seq);
            ps.executeUpdate();
        }
    }

    /** 撤回为草稿时清掉快照：草稿一律看题库里的当前内容，重新发布时再拍一次。 */
    public void clearSnapshots(long practiceId) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE practice_question SET snapshot_json = NULL WHERE practice_id = ?")) {
            ps.setLong(1, practiceId);
            ps.executeUpdate();
        }
    }

    public void deleteByPractice(long practiceId) throws SQLException {
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM practice_question WHERE practice_id = ?")) {
            ps.setLong(1, practiceId);
            ps.executeUpdate();
        }
    }

    /**
     * 随机组卷的候选题：本课程、已启用、符合这条配额、还不在这份试卷里。
     * 一级知识点连同它的子知识点（和题库筛选一致）。
     */
    public List<Long> findCandidateIds(long courseId, long practiceId, RandomQuota quota) throws SQLException {
        StringBuilder sql = new StringBuilder("""
                SELECT q.id FROM question q
                JOIN knowledge_point kp ON kp.id = q.kp_id
                WHERE q.course_id = ? AND q.status = 'ENABLED' AND (q.kp_id = ? OR kp.parent_id = ?)
                  AND NOT EXISTS (SELECT 1 FROM practice_question pq WHERE pq.practice_id = ? AND pq.question_id = q.id)
                """);
        List<Object> params = new ArrayList<>(List.of(courseId, quota.getKpId(), quota.getKpId(), practiceId));
        if (quota.getType() != null) {
            sql.append(" AND q.type = ?");
            params.add(quota.getType().name());
        }
        if (quota.getDifficulty() != null) {
            sql.append(" AND q.difficulty = ?");
            params.add(quota.getDifficulty());
        }
        sql.append(" ORDER BY q.id");
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            List<Long> ids = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
            return ids;
        }
    }

    /**
     * 随机组卷页的参考表：每个知识点（只算题目直接挂的那个）各难度还有几道可抽的题。
     * 返回 kpId → [_, 易, 中, 难]，下标就是难度。
     */
    public Map<Long, int[]> countAvailable(long courseId, long practiceId) throws SQLException {
        String sql = """
                SELECT q.kp_id, q.difficulty, COUNT(*) FROM question q
                WHERE q.course_id = ? AND q.status = 'ENABLED'
                  AND NOT EXISTS (SELECT 1 FROM practice_question pq WHERE pq.practice_id = ? AND pq.question_id = q.id)
                GROUP BY q.kp_id, q.difficulty
                """;
        Map<Long, int[]> counts = new HashMap<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            ps.setLong(2, practiceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    counts.computeIfAbsent(rs.getLong(1), k -> new int[4])[rs.getInt(2)] = rs.getInt(3);
                }
            }
        }
        return counts;
    }

    private PracticeQuestion map(ResultSet rs) throws SQLException {
        PracticeQuestion pq = new PracticeQuestion();
        pq.setPracticeId(rs.getLong("practice_id"));
        pq.setSeq(rs.getInt("seq"));
        pq.setQuestionId(rs.getLong("question_id"));
        pq.setScore(rs.getBigDecimal("score"));
        String snapshot = rs.getString("snapshot_json");
        if (snapshot != null) {
            pq.setContent(QuestionSnapshot.fromJson(snapshot));
        } else {
            Question q = new Question();
            q.setId(pq.getQuestionId());
            q.setCourseId(rs.getLong("course_id"));
            q.setKpId(rs.getLong("kp_id"));
            q.setType(QuestionType.valueOf(rs.getString("type")));
            q.setStem(rs.getString("stem"));
            q.setOptionsJson(rs.getString("options_json"));
            q.setAnswer(rs.getString("answer"));
            q.setAnalysis(rs.getString("analysis"));
            q.setDifficulty(rs.getInt("difficulty"));
            q.setKpName(rs.getString("kp_name"));
            pq.setContent(QuestionSnapshot.of(q, pq.getScore()));
            pq.setLiveStatus(QuestionStatus.valueOf(rs.getString("status")));
        }
        return pq;
    }
}
