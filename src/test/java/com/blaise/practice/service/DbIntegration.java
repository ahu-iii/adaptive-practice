package com.blaise.practice.service;

import com.blaise.practice.ai.AiConfig;
import com.blaise.practice.model.Practice;
import com.blaise.practice.util.DbUtil;
import com.blaise.practice.util.Env;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestWatcher;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 集成测试的公共部分：连真实的 MySQL，走真实的 Service、DAO 和事务。
 * <ul>
 *     <li>用单独的测试库（默认 adaptive_practice_test，名字必须以 _test 结尾），整个测试进程开始时按
 *     sql/schema.sql 删掉重建一次；地址从 DB_URL 换库名得到，账号用 DB_USER / DB_PASSWORD
 *     （都可以用 IT_DB_URL、IT_DB_USER、IT_DB_PASSWORD 单独指定）。</li>
 *     <li>每个测试方法之前清空所有表，重新放一份最小的数据（见 {@link #seed}），再通过 Service 发布一次练习，
 *     所以试卷快照是真的。</li>
 * </ul>
 * 运行：scripts/run-it.sh 或 mvn -Pit test。类名以 IT 结尾，平时的 mvn test 不会跑。
 */
@ExtendWith(DbIntegration.Progress.class)
abstract class DbIntegration {

    // 固定的测试数据 id（见 seed）
    static final long TEACHER_A = 1;
    static final long TEACHER_B = 2;
    static final long STUDENT_1 = 3;
    static final long STUDENT_2 = 4;
    /** 没选任何课的学生。 */
    static final long OUTSIDER = 5;
    static final long COURSE_A = 1;
    static final long COURSE_B = 2;
    /** 课程 A 的题：单选（答案 B）、多选（答案 A,C）、判断（答案 T）。 */
    static final long Q_SINGLE = 1;
    static final long Q_MULTI = 2;
    static final long Q_JUDGE = 3;
    /** 课程 B（教师 B）的题。 */
    static final long Q_OF_B = 10;

    private static final Pattern URL = Pattern.compile("^(jdbc:mysql://[^/]+/)([^?]+)(\\?.*)?$");
    private static boolean ready;
    private static String schema;

    final PracticeService practiceService = new PracticeService();
    final QuestionService questionService = new QuestionService();
    final AnswerService answerService = new AnswerService();
    final GradingService gradingService = new GradingService();

    /** 每个测试开始时发布好的练习：课程 A，三道客观题，一小时后截止。 */
    long practiceId;

    @BeforeEach
    void resetData() throws Exception {
        prepareDatabase();
        try (Connection conn = DbUtil.getConnection(); Statement st = conn.createStatement()) {
            st.execute("SET FOREIGN_KEY_CHECKS = 0");
            for (String table : tables(conn)) {
                st.execute("TRUNCATE TABLE `" + table + "`");
            }
            st.execute("SET FOREIGN_KEY_CHECKS = 1");
        }
        seed();
        practiceId = publishPractice("第一次练习", TEACHER_A, COURSE_A, List.of(Q_SINGLE, Q_MULTI, Q_JUDGE));
    }

    // ---------- 建库 ----------

    private static synchronized void prepareDatabase() throws Exception {
        if (ready) {
            return;
        }
        if (AiConfig.enabled()) {
            throw new IllegalStateException("集成测试要关掉 AI（AI_ENABLED=false），用 mvn -Pit test 或 scripts/run-it.sh 运行");
        }
        String base = Env.get("IT_DB_URL", Env.get("DB_URL"));
        String user = Env.get("IT_DB_USER", Env.get("DB_USER"));
        String password = Env.get("IT_DB_PASSWORD", Env.get("DB_PASSWORD", ""));
        if (base == null || user == null) {
            throw new IllegalStateException("没有数据库配置：用 scripts/run-it.sh 运行，或者先 source setenv.sh");
        }
        Matcher m = URL.matcher(base);
        if (!m.matches()) {
            throw new IllegalStateException("看不懂数据库地址，应该形如 jdbc:mysql://主机:端口/库名?参数");
        }
        String name = m.group(2).endsWith("_test") ? m.group(2) : m.group(2) + "_test";
        // 库会被删掉重建：名字只能是字母数字下划线，而且必须以 _test 结尾，绝不能是开发库
        if (!name.matches("[A-Za-z0-9_]+_test")) {
            throw new IllegalStateException("测试库的名字必须以 _test 结尾：" + name);
        }
        String params = m.group(3) == null ? "" : m.group(3);
        schema = name;

        String script = Files.readString(Path.of("sql", "schema.sql"), StandardCharsets.UTF_8)
                .replaceAll("\\badaptive_practice\\b", name);
        String serverUrl = m.group(1) + params + (params.isEmpty() ? "?" : "&") + "allowMultiQueries=true";
        try (Connection conn = DriverManager.getConnection(serverUrl, user, password);
             Statement st = conn.createStatement()) {
            st.execute(script);
        }
        DbUtil.init(m.group(1) + name + params, user, password);
        ready = true;
        System.out.println("\n集成测试库 " + name + " 已按 sql/schema.sql 重建\n");
    }

    private static List<String> tables(Connection conn) throws SQLException {
        List<String> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = ? AND table_type = 'BASE TABLE'")) {
            ps.setString(1, schema);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(rs.getString(1));
                }
            }
        }
        return list;
    }

    // ---------- 测试数据 ----------

    /** 两位教师各一门课；学生 1、2 选了课程 A，学生 OUTSIDER 什么都没选；课程 A 三道客观题，课程 B 一道。 */
    private void seed() throws SQLException {
        exec("""
                INSERT INTO `user` (id, username, password_hash, real_name, role) VALUES
                    (1, 'teacher_a', 'x', '教师甲', 'TEACHER'), (2, 'teacher_b', 'x', '教师乙', 'TEACHER'),
                    (3, 'student_1', 'x', '学生一', 'STUDENT'), (4, 'student_2', 'x', '学生二', 'STUDENT'),
                    (5, 'outsider', 'x', '没选课的学生', 'STUDENT')""");
        exec("INSERT INTO course (id, name, teacher_id) VALUES (1, '课程 A', 1), (2, '课程 B', 2)");
        exec("INSERT INTO course_student (course_id, student_id) VALUES (1, 3), (1, 4)");
        exec("INSERT INTO knowledge_point (id, course_id, name) VALUES (1, 1, '知识点 A'), (2, 2, '知识点 B')");
        exec("""
                INSERT INTO question (id, course_id, kp_id, type, stem, options_json, answer, analysis, created_by) VALUES
                    (1, 1, 1, 'SINGLE', '单选题', '[{"key":"A","text":"甲"},{"key":"B","text":"乙"},{"key":"C","text":"丙"}]', 'B', '单选解析', 1),
                    (2, 1, 1, 'MULTIPLE', '多选题', '[{"key":"A","text":"甲"},{"key":"B","text":"乙"},{"key":"C","text":"丙"}]', 'A,C', '多选解析', 1),
                    (3, 1, 1, 'JUDGE', '判断题', NULL, 'T', '判断解析', 1),
                    (10, 2, 2, 'JUDGE', '教师乙的题', NULL, 'F', NULL, 2)""");
    }

    /** 走 Service 建草稿、加题、发布（发布时写试卷快照）。一小时前开始，一小时后截止。 */
    long publishPractice(String title, long teacherId, long courseId, List<Long> questionIds) throws SQLException {
        Practice p = new Practice();
        p.setCourseId(courseId);
        p.setTitle(title);
        p.setStartAt(LocalDateTime.now().minusHours(1).withNano(0));
        p.setEndAt(LocalDateTime.now().plusHours(1).withNano(0));
        long id = practiceService.create(p, teacherId);
        practiceService.addQuestions(id, teacherId, questionIds);
        practiceService.publish(id, teacherId);
        return id;
    }

    /** 学生开始作答并保存一份答案：单选对、多选少选（得一半）、判断错。 */
    void startAndAnswer(long studentId) throws SQLException {
        answerService.start(practiceId, studentId);
        answerService.save(practiceId, studentId, Map.of(
                Q_SINGLE, List.of("B"), Q_MULTI, List.of("A"), Q_JUDGE, List.of("F")));
    }

    /** 上面那份答案应得的分数：单选满分 + 多选一半。分值从试卷里读，不写死默认值。 */
    BigDecimal expectedScore() throws SQLException {
        return paperScore(Q_SINGLE).add(paperScore(Q_MULTI).divide(BigDecimal.valueOf(2)));
    }

    BigDecimal paperScore(long questionId) throws SQLException {
        return new BigDecimal(one("SELECT score FROM practice_question WHERE practice_id = ? AND question_id = ?",
                practiceId, questionId));
    }

    /** 把练习的截止时间改到一分钟前，模拟“到点了”。 */
    void passDeadline() throws SQLException {
        exec("UPDATE practice SET end_at = ? WHERE id = ?", LocalDateTime.now().minusMinutes(1), practiceId);
    }

    // ---------- 直接查库 ----------

    static int exec(String sql, Object... args) throws SQLException {
        try (Connection conn = DbUtil.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            return ps.executeUpdate();
        }
    }

    /** 第一行第一列，转成字符串；没有行或为 NULL 返回 null。 */
    static String one(String sql, Object... args) throws SQLException {
        try (Connection conn = DbUtil.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    static long count(String sql, Object... args) throws SQLException {
        return Long.parseLong(one(sql, args));
    }

    String submissionStatus(long studentId) throws SQLException {
        return one("SELECT status FROM submission WHERE practice_id = ? AND student_id = ?", practiceId, studentId);
    }

    // ---------- 并发 ----------

    /** 一次并发调用的结果：返回值，或者抛出的异常。 */
    record Outcome<T>(T value, Throwable error) {
        boolean ok() {
            return error == null;
        }

        boolean conflict() {
            return error instanceof BizException biz && biz.getHttpStatus() == 409;
        }
    }

    /** 让这些任务尽量在同一时刻开始（都就位后一起放行），等它们全部结束。 */
    static <T> List<Outcome<T>> race(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch readyLatch = new CountDownLatch(tasks.size());
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<Outcome<T>>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    readyLatch.countDown();
                    go.await();
                    try {
                        return new Outcome<>(task.call(), null);
                    } catch (Throwable e) {
                        return new Outcome<T>(null, e);
                    }
                }));
            }
            readyLatch.await();
            go.countDown();
            List<Outcome<T>> outcomes = new ArrayList<>();
            for (Future<Outcome<T>> f : futures) {
                outcomes.add(f.get(30, TimeUnit.SECONDS));
            }
            return outcomes;
        } finally {
            pool.shutdownNow();
        }
    }

    /** 每个场景跑完在控制台打一行，演示时一眼能看到测了什么。 */
    static class Progress implements TestWatcher {
        @Override
        public void testSuccessful(ExtensionContext context) {
            System.out.println("  通过  " + context.getDisplayName());
        }

        @Override
        public void testFailed(ExtensionContext context, Throwable cause) {
            System.out.println("  失败  " + context.getDisplayName() + "：" + cause.getMessage());
        }
    }
}
