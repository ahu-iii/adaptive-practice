package com.blaise.practice.dao;

import com.blaise.practice.model.PracticeStatus;
import com.blaise.practice.model.QuestionSnapshot;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.util.DbUtil;
import com.blaise.practice.util.Scores;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 教师统计页的只读汇总查询（spec §1“统计”），跨 practice / submission / answer_record / wrong_item 几张表，
 * 不写任何数据，所以单独放一个 DAO。调用方先用 {@code CourseService#requireOwned} 确认课程属于当前教师，
 * 这里只按 course_id 过滤。
 * <p>
 * 口径：只统计已发布过的练习（草稿没有快照，也没人作答）；只算已交卷的答卷（作答中的不算）；
 * 正确率的分母是“已判出对错”的答案，还没复核的简答题不算进去；简答题满分才算答对（和错题收录同一口径）。
 */
public class StatsDao {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 每份练习一行：交卷人数、已出分人数、平均分（只算已出分的）、整份练习的答题正确率。最近截止的排前面。 */
    public List<PracticeStat> practiceStats(long courseId) throws SQLException {
        String sql = """
                SELECT p.id, p.title, p.status, p.end_at,
                       (SELECT COUNT(*) FROM practice_question pq WHERE pq.practice_id = p.id) AS question_count,
                       (SELECT COALESCE(SUM(pq.score), 0) FROM practice_question pq WHERE pq.practice_id = p.id) AS full_score,
                       (SELECT COUNT(*) FROM course_student cs WHERE cs.course_id = p.course_id) AS enrolled,
                       (SELECT COUNT(*) FROM submission s WHERE s.practice_id = p.id AND s.status <> 'IN_PROGRESS') AS submitted,
                       (SELECT COUNT(*) FROM submission s WHERE s.practice_id = p.id AND s.status = 'GRADED') AS graded,
                       (SELECT AVG(s.total_score) FROM submission s WHERE s.practice_id = p.id AND s.status = 'GRADED') AS avg_score,
                       (SELECT COUNT(ar.is_correct) FROM answer_record ar JOIN submission s ON s.id = ar.submission_id
                        WHERE s.practice_id = p.id AND s.status <> 'IN_PROGRESS') AS judged,
                       (SELECT COALESCE(SUM(ar.is_correct), 0) FROM answer_record ar JOIN submission s ON s.id = ar.submission_id
                        WHERE s.practice_id = p.id AND s.status <> 'IN_PROGRESS') AS correct
                FROM practice p
                WHERE p.course_id = ? AND p.status <> 'DRAFT'
                ORDER BY p.end_at DESC, p.id DESC
                """;
        List<PracticeStat> list = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new PracticeStat(rs.getLong("id"), rs.getString("title"),
                            PracticeStatus.valueOf(rs.getString("status")), rs.getObject("end_at", LocalDateTime.class),
                            rs.getInt("question_count"), rs.getBigDecimal("full_score"), rs.getInt("enrolled"),
                            rs.getInt("submitted"), rs.getInt("graded"), rs.getBigDecimal("avg_score"),
                            rs.getInt("judged"), rs.getInt("correct"), new ArrayList<>()));
                }
            }
        }
        return list;
    }

    /** 这门课所有已发布练习的每道题：已判出对错的份数、答对份数、平均得分。题目内容取快照。 */
    public List<QuestionStat> questionStats(long courseId) throws SQLException {
        String sql = """
                SELECT pq.practice_id, pq.seq, pq.score, pq.snapshot_json,
                       COALESCE(a.judged, 0) AS judged, COALESCE(a.correct, 0) AS correct, a.avg_score
                FROM practice p
                JOIN practice_question pq ON pq.practice_id = p.id
                LEFT JOIN (
                    SELECT s.practice_id, ar.question_id, COUNT(ar.is_correct) AS judged,
                           SUM(ar.is_correct) AS correct, AVG(ar.final_score) AS avg_score
                    FROM submission s
                    JOIN practice sp ON sp.id = s.practice_id
                    JOIN answer_record ar ON ar.submission_id = s.id
                    WHERE sp.course_id = ? AND s.status <> 'IN_PROGRESS'
                    GROUP BY s.practice_id, ar.question_id
                ) a ON a.practice_id = pq.practice_id AND a.question_id = pq.question_id
                WHERE p.course_id = ? AND p.status <> 'DRAFT'
                ORDER BY pq.practice_id, pq.seq
                """;
        List<QuestionStat> list = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new QuestionStat(rs.getLong("practice_id"), rs.getInt("seq"), rs.getBigDecimal("score"),
                            QuestionSnapshot.fromJson(rs.getString("snapshot_json")), rs.getInt("judged"),
                            rs.getInt("correct"), rs.getBigDecimal("avg_score")));
                }
            }
        }
        return list;
    }

    /**
     * 高频错题：按“错过这道题的学生数”从多到少，同样多的按累计错误次数。题目内容取题库里的当前内容（错题本也是这样）。
     *
     * @param limit 最多几道；null 表示全部（导出用）
     */
    public List<WrongStat> wrongStats(long courseId, Integer limit) throws SQLException {
        String sql = """
                SELECT q.id, q.type, q.stem, q.difficulty,
                       CASE WHEN p.id IS NULL THEN kp.name ELSE CONCAT(p.name, ' / ', kp.name) END AS kp_name,
                       COUNT(*) AS students, SUM(w.wrong_count) AS wrong_times,
                       SUM(w.status = 'REVIEWING') AS reviewing
                FROM wrong_item w
                JOIN question q ON q.id = w.question_id
                JOIN knowledge_point kp ON kp.id = q.kp_id
                LEFT JOIN knowledge_point p ON p.id = kp.parent_id
                WHERE w.course_id = ?
                GROUP BY q.id, q.type, q.stem, q.difficulty, kp.name, p.id, p.name
                ORDER BY students DESC, wrong_times DESC, q.id
                """ + (limit == null ? "" : " LIMIT ?");
        List<WrongStat> list = new ArrayList<>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            if (limit != null) {
                ps.setInt(2, limit);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new WrongStat(rs.getLong("id"), QuestionType.valueOf(rs.getString("type")),
                            rs.getString("stem"), rs.getInt("difficulty"), rs.getString("kp_name"),
                            rs.getInt("students"), rs.getInt("wrong_times"), rs.getInt("reviewing")));
                }
            }
        }
        return list;
    }

    /** 正确率百分比（四舍五入）；分母为 0 返回 null。 */
    static Integer percent(int part, int whole) {
        return whole <= 0 ? null : BigDecimal.valueOf(part * 100L)
                .divide(BigDecimal.valueOf(whole), 0, RoundingMode.HALF_UP).intValue();
    }

    /** 平均分保留一位小数（和分值的 DECIMAL(5,1) 一致）。 */
    static BigDecimal oneDecimal(BigDecimal value) {
        return value == null ? null : value.setScale(1, RoundingMode.HALF_UP);
    }

    /** 一份练习的汇总；questions 由调用方按 practiceId 填进去。 */
    public record PracticeStat(long id, String title, PracticeStatus status, LocalDateTime endAt, int questionCount,
                               BigDecimal fullScore, int enrolled, int submitted, int graded, BigDecimal avgScore,
                               int judged, int correct, List<QuestionStat> questions) {
        public long getId() {
            return id;
        }

        public String getTitle() {
            return title;
        }

        public PracticeStatus getStatus() {
            return status;
        }

        public String getEndAtText() {
            return endAt.format(TIME);
        }

        public int getQuestionCount() {
            return questionCount;
        }

        public String getFullScoreText() {
            return Scores.format(fullScore);
        }

        public int getEnrolled() {
            return enrolled;
        }

        public int getSubmitted() {
            return submitted;
        }

        public int getGraded() {
            return graded;
        }

        /** 已出分答卷的平均分；还没有出分的为 null。 */
        public BigDecimal getAvgScore() {
            return oneDecimal(avgScore);
        }

        public String getAvgScoreText() {
            return avgScore == null ? "" : Scores.format(getAvgScore());
        }

        /** 整份练习所有已判答案的正确率；还没有已判的答案为 null。 */
        public Integer getAccuracyPercent() {
            return percent(correct, judged);
        }

        public List<QuestionStat> getQuestions() {
            return questions;
        }
    }

    public record QuestionStat(long practiceId, int seq, BigDecimal score, QuestionSnapshot question, int judged,
                               int correct, BigDecimal avgScore) {
        public long getPracticeId() {
            return practiceId;
        }

        public int getSeq() {
            return seq;
        }

        public String getScoreText() {
            return Scores.format(score);
        }

        public QuestionSnapshot getQuestion() {
            return question;
        }

        public int getJudged() {
            return judged;
        }

        public int getCorrect() {
            return correct;
        }

        public Integer getAccuracyPercent() {
            return percent(correct, judged);
        }

        public BigDecimal getAvgScore() {
            return oneDecimal(avgScore);
        }

        public String getAvgScoreText() {
            return avgScore == null ? "" : Scores.format(getAvgScore());
        }
    }

    public record WrongStat(long questionId, QuestionType type, String stem, int difficulty, String kpName,
                            int students, int wrongTimes, int reviewing) {
        public long getQuestionId() {
            return questionId;
        }

        public QuestionType getType() {
            return type;
        }

        public String getStem() {
            return stem;
        }

        public String getDifficultyLabel() {
            return switch (difficulty) {
                case 1 -> "易";
                case 3 -> "难";
                default -> "中";
            };
        }

        public String getKpName() {
            return kpName;
        }

        /** 错过这道题的学生数。 */
        public int getStudents() {
            return students;
        }

        /** 累计错误次数（每名学生的错误次数相加）。 */
        public int getWrongTimes() {
            return wrongTimes;
        }

        /** 其中还在复习中的学生数。 */
        public int getReviewing() {
            return reviewing;
        }
    }
}
