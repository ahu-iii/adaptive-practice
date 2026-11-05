package com.blaise.practice.service;

import com.blaise.practice.ai.AiException;
import com.blaise.practice.ai.AiFeature;
import com.blaise.practice.ai.AiOutputValidator;
import com.blaise.practice.ai.AiOutputValidator.GeneratedQuestions;
import com.blaise.practice.dao.QuestionDao;
import com.blaise.practice.model.Course;
import com.blaise.practice.model.KnowledgePoint;
import com.blaise.practice.model.LoginUser;
import com.blaise.practice.model.Page;
import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionQuery;
import com.blaise.practice.model.QuestionStatus;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.util.TxManager;

import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * AI 出题与审核（M5，spec §3.1、§5）：教师选知识点、题型、难度、数量（最多 10 道）→ 线程池里调模型 →
 * 输出逐题校验（{@link AiOutputValidator#parseQuestions}），合格的存为“待审核”，不合格的重试一次、仍不合格就丢弃并告诉教师丢了几道 →
 * 教师逐题通过（可先修改）或驳回。只有通过的题才能被组卷。
 * <p>
 * 选的是有子知识点的一级知识点时，提示词里列出子知识点，模型给每道题标上所属的子知识点，
 * 由 {@link KpClassifier} 对回 id（对不上的留在一级知识点上）；完成提示里告诉教师每个子知识点各归了几道。
 * <p>
 * 出题要十几秒，不能占着请求线程等：提交后返回一个任务号，页面每两秒刷新看进度。
 * 任务进度只存在内存里（应用重启就没了，教师重新点一次即可）；生成的题一入库就是持久的。
 */
public class AiQuestionService {

    private static final Logger LOG = Logger.getLogger(AiQuestionService.class.getName());

    public static final int MAX_COUNT = 10;
    /** 任务进度保留多久，过期的在下次提交时清掉。 */
    private static final long JOB_TTL_MINUTES = 60;

    private static final Map<String, Job> JOBS = new ConcurrentHashMap<>();
    private static final SecureRandom RANDOM = new SecureRandom();

    private final QuestionDao questionDao = new QuestionDao();
    private final QuestionService questionService = new QuestionService();
    private final KnowledgePointService kpService = new KnowledgePointService();
    private final CourseService courseService = new CourseService();
    private final AiService aiService = new AiService();

    /**
     * 提交一次出题。先在请求线程里校验参数、归属和额度，再交给线程池。
     *
     * @return 任务号，页面拿它查进度
     */
    public String start(long kpId, QuestionType type, int difficulty, int count, LoginUser teacher) throws SQLException {
        AiService.requireEnabled();
        if (type == null) {
            throw new BizException("请选择题型");
        }
        if (difficulty < 1 || difficulty > 3) {
            throw new BizException("难度只能是易、中、难");
        }
        if (count < 1 || count > MAX_COUNT) {
            throw new BizException("一次最多生成 " + MAX_COUNT + " 道题");
        }
        KnowledgePoint kp = kpService.requireOwned(kpId, teacher.getId());
        Course course = courseService.requireOwned(kp.getCourseId(), teacher.getId());
        List<KnowledgePoint> all = kpService.listByCourse(kp.getCourseId());
        String kpName = kp.isTopLevel() ? kp.getName() : kpPath(kp, all);
        KpClassifier classifier = new KpClassifier(kp,
                all.stream().filter(k -> kp.getId().equals(k.getParentId())).toList());
        Map<Long, String> kpNames = all.stream().collect(Collectors.toMap(KnowledgePoint::getId, KnowledgePoint::getName));
        aiService.requireQuota(teacher);

        purgeExpired();
        Job job = new Job(newId(), teacher.getId(), course.getName() + " · " + kpName, type, count);
        JOBS.put(job.id, job);
        Request r = new Request(course.getId(), course.getName(), kp.getId(), kpName, classifier, kpNames,
                type, difficulty, count, teacher.getId());
        if (!AiTaskQueue.submit("gen:" + job.id, () -> run(job, r))) {
            JOBS.remove(job.id);
            throw new BizException(503, "AI 任务太多，请稍后再试");
        }
        return job.id;
    }

    /** 查任务进度，只查得到自己的；不存在（过期、重启过）返回 null。 */
    public Job job(String id, long teacherId) {
        Job job = id == null ? null : JOBS.get(id);
        return job != null && job.teacherId == teacherId ? job : null;
    }

    /** 待审核的题（只有 AI 生成的题会是待审核），新生成的在前。 */
    public Page<Question> pending(long teacherId, int page) throws SQLException {
        QuestionQuery q = new QuestionQuery();
        q.setStatus(QuestionStatus.PENDING_REVIEW);
        q.setPage(Math.max(page, 1));
        return questionService.page(q, teacherId);
    }

    /** AI 出题的采纳情况，报告里用（spec §14：AI 出题采纳率）。 */
    public Adoption adoption(long teacherId) throws SQLException {
        Map<QuestionStatus, Integer> c = questionDao.countAiByStatus(teacherId);
        int enabled = c.getOrDefault(QuestionStatus.ENABLED, 0) + c.getOrDefault(QuestionStatus.DISABLED, 0);
        return new Adoption(c.getOrDefault(QuestionStatus.PENDING_REVIEW, 0), enabled, c.getOrDefault(QuestionStatus.REJECTED, 0));
    }

    /** 审核：通过 → 已启用，驳回 → 已驳回（保留，用来统计采纳率）。状态机校验在 QuestionService 里。 */
    public Question review(long id, long teacherId, boolean approve) throws SQLException {
        Question q = questionService.require(id, teacherId);
        if (q.getStatus() != QuestionStatus.PENDING_REVIEW) {
            throw new BizException("这道题已经审核过了（" + q.getStatus().getLabel() + "）");
        }
        return questionService.changeStatus(id, teacherId, approve ? QuestionStatus.ENABLED : QuestionStatus.REJECTED);
    }

    // ---------- 在 AI 任务线程池里执行 ----------

    private void run(Job job, Request r) {
        List<Question> valid = new ArrayList<>();
        String lastError = null;
        // 第一次不够数（不合格被丢、调用失败）就再要一次差的那几道，最多两次
        for (int attempt = 1; attempt <= 2 && valid.size() < r.count(); attempt++) {
            int ask = r.count() - valid.size();
            try {
                GeneratedQuestions g = aiService.call(AiFeature.GEN_QUESTION, r.teacherId(), vars(r, ask),
                        content -> AiOutputValidator.parseQuestions(content, r.type(), r.difficulty(), r.courseId(),
                                r.classifier()::resolve));
                valid.addAll(g.valid().subList(0, Math.min(ask, g.valid().size())));
                if (g.invalid() > 0) {
                    LOG.info("AI 出题第 " + attempt + " 次有 " + g.invalid() + " 道不合格：" + String.join(" | ", g.reasons()));
                }
            } catch (AiException e) {
                if (Thread.currentThread().isInterrupted()) {
                    job.fail("应用正在关闭，出题被中断，请稍后重试");
                    return;
                }
                lastError = e.getMessage();
            }
        }
        try {
            int[] saved = save(valid, r);
            job.spread = r.classifier().hasChoices() ? spread(valid, r) : null; // 在 finish 之前写，页面看到 done 时分布已就绪
            job.finish(saved[0], r.count() - valid.size(), saved[1], valid.isEmpty() ? lastError : null);
        } catch (RuntimeException e) {
            LOG.severe("保存 AI 生成的题目失败：" + e);
            job.fail("保存题目时出错，请重试");
        }
    }

    /** 入库（同一个事务），和题库里已有的、这次自己生成的重复题都跳过。返回 [存了几道, 重复几道]。 */
    private int[] save(List<Question> questions, Request r) {
        return TxManager.inTx(() -> {
            Set<String> keys = questionDao.findDedupKeys(r.courseId());
            int saved = 0;
            int duplicates = 0;
            for (Question q : questions) {
                if (!keys.add(QuestionDao.dedupKey(q.getType(), q.getStem()))) {
                    duplicates++;
                    continue;
                }
                q.setCreatedBy(r.teacherId());
                q.setId(questionDao.insert(q));
                saved++;
            }
            return new int[]{saved, duplicates};
        });
    }

    /** 这次存下来的题各归到了哪个知识点：“集合框架 3 道、泛型 2 道、未细分 1 道”。 */
    private static String spread(List<Question> saved, Request r) {
        Map<String, Integer> byKp = new LinkedHashMap<>();
        for (String name : r.classifier().choiceNames()) {
            byKp.put(name, 0);
        }
        int unsorted = 0;
        for (Question q : saved) {
            if (q.getId() == null) {
                continue; // 重复题没存
            }
            if (q.getKpId() == r.kpId()) {
                unsorted++;
            } else {
                byKp.merge(r.kpNames().get(q.getKpId()), 1, Integer::sum);
            }
        }
        String text = byKp.entrySet().stream().filter(e -> e.getValue() > 0)
                .map(e -> "“" + e.getKey() + "” " + e.getValue() + " 道").collect(Collectors.joining("、"));
        if (unsorted > 0) {
            text = (text.isEmpty() ? "" : text + "，") + unsorted + " 道没对上子知识点、留在“" + r.kpName() + "”下";
        }
        return text.isEmpty() ? null : text;
    }

    private static Map<String, String> vars(Request r, int count) {
        return Map.of(
                "course", r.courseName(),
                "kp", r.kpName(),
                "type", r.type().getLabel() + "题",
                "type_code", r.type().name(),
                "difficulty", switch (r.difficulty()) {
                    case 1 -> "易（基础概念、直接记忆）";
                    case 3 -> "难（综合运用、需要推理）";
                    default -> "中（理解和简单应用）";
                },
                "difficulty_code", String.valueOf(r.difficulty()),
                "count", String.valueOf(count),
                "format", formatOf(r.type()),
                "kp_rule", r.classifier().promptRule(),
                "kp_choices", String.join("\n", r.classifier().choiceNames()));
    }

    /** 每种题型的选项和答案字段怎么写，拼进提示词。 */
    static String formatOf(QuestionType type) {
        return switch (type) {
            case SINGLE -> """
                    - "options": 4 个选项文字组成的数组，不要带 A、B 这样的前缀
                    - "answer": 正确选项的字母，只有一个，例如 "B\"""";
            case MULTIPLE -> """
                    - "options": 4 到 5 个选项文字组成的数组，不要带 A、B 这样的前缀
                    - "answer": 所有正确选项字母组成的数组，至少两个，例如 ["A", "C"]""";
            case JUDGE -> """
                    - "answer": true 表示说法正确，false 表示说法错误；正确和错误的题都要有""";
            case BLANK -> """
                    - 题干里每个空写成 ____（四个下划线）
                    - "answer": 数组，每个空一项，每项是这个空所有可接受答案组成的数组，例如 [["final"], ["static", "static 关键字"]]，空的个数要和题干里的 ____ 一致""";
            case SHORT -> """
                    - "answer": 参考答案，分条写出得分要点，老师会对照它给学生打分""";
        };
    }

    private static String kpPath(KnowledgePoint kp, List<KnowledgePoint> all) {
        return all.stream().filter(p -> p.getId().equals(kp.getParentId())).findFirst()
                .map(p -> p.getName() + " / " + kp.getName()).orElse(kp.getName());
    }

    private static String newId() {
        byte[] b = new byte[9];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    private static void purgeExpired() {
        LocalDateTime limit = LocalDateTime.now().minusMinutes(JOB_TTL_MINUTES);
        JOBS.values().removeIf(j -> j.createdAt.isBefore(limit));
    }

    private record Request(long courseId, String courseName, long kpId, String kpName, KpClassifier classifier,
                           Map<Long, String> kpNames, QuestionType type,
                           int difficulty, int count, long teacherId) {
    }

    /** 一次出题任务的进度。字段由线程池写、请求线程读，用 volatile。 */
    public static class Job {
        private final String id;
        private final long teacherId;
        private final String target;
        private final QuestionType type;
        private final int count;
        private final LocalDateTime createdAt = LocalDateTime.now();
        private volatile boolean done;
        private volatile int saved;
        private volatile int discarded;
        private volatile int duplicates;
        private volatile String error;
        /** 选一级知识点时，存下的题在各子知识点上的分布（给教师看的一句话）；不需要归类时为 null。 */
        private volatile String spread;

        Job(String id, long teacherId, String target, QuestionType type, int count) {
            this.id = id;
            this.teacherId = teacherId;
            this.target = target;
            this.type = type;
            this.count = count;
        }

        void finish(int saved, int discarded, int duplicates, String error) {
            this.saved = saved;
            this.discarded = discarded;
            this.duplicates = duplicates;
            this.error = error;
            this.done = true;
        }

        void fail(String error) {
            finish(0, count, 0, error);
        }

        public String getId() {
            return id;
        }

        public String getTarget() {
            return target;
        }

        public QuestionType getType() {
            return type;
        }

        public int getCount() {
            return count;
        }

        public boolean isDone() {
            return done;
        }

        public int getSaved() {
            return saved;
        }

        /** 两次都没生成出合格题目而丢掉的道数。 */
        public int getDiscarded() {
            return discarded;
        }

        public int getDuplicates() {
            return duplicates;
        }

        /** 一道也没生成出来时的原因（给教师看的只是概括，详细的在 ai_call_log）。 */
        public boolean isFailed() {
            return done && saved == 0;
        }

        public String getError() {
            return error;
        }

        public String getSpread() {
            return spread;
        }
    }

    /** AI 出题采纳情况。通过的包括之后被停用的。 */
    public record Adoption(int pending, int approved, int rejected) {
        public int getPending() {
            return pending;
        }

        public int getApproved() {
            return approved;
        }

        public int getRejected() {
            return rejected;
        }

        public int getTotal() {
            return pending + approved + rejected;
        }

        /** 采纳率（已审核的里面通过的比例），百分数取整；还没审核过返回 -1。 */
        public int getRate() {
            int reviewed = approved + rejected;
            return reviewed == 0 ? -1 : Math.round(approved * 100f / reviewed);
        }
    }
}
