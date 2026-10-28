package com.blaise.practice.service;

import com.blaise.practice.ai.AiConfig;
import com.blaise.practice.ai.AiException;
import com.blaise.practice.ai.AiFeature;
import com.blaise.practice.ai.AiOutputValidator;
import com.blaise.practice.ai.AiOutputValidator.GradeSuggestion;
import com.blaise.practice.ai.PromptLoader;
import com.blaise.practice.dao.AnswerRecordDao;
import com.blaise.practice.dao.AnswerRecordDao.AiGradeInput;
import com.blaise.practice.dao.AnswerRecordDao.ReviewTarget;
import com.blaise.practice.dao.PracticeDao;
import com.blaise.practice.dao.SubmissionDao;
import com.blaise.practice.dao.WrongItemDao;
import com.blaise.practice.model.AiStatus;
import com.blaise.practice.model.Practice;
import com.blaise.practice.model.PracticeQuestion;
import com.blaise.practice.model.QuestionSnapshot;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.model.ShortAnswer;
import com.blaise.practice.model.Submission;
import com.blaise.practice.model.SubmissionStatus;
import com.blaise.practice.util.JsonUtil;
import com.blaise.practice.util.Scores;
import com.blaise.practice.util.TxManager;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 简答题（M5，spec §3.3、§5）：交卷后 AI 异步给建议分，教师复核给最终分。
 * <ul>
 *     <li>AI 建议分（{@link #runAiGrade}）只写 ai_score / ai_comment，不算成绩；失败标记 FAILED，教师照常手动给分。</li>
 *     <li>教师复核（{@link #score}）：写最终分 → 这份答卷的简答题全部复核完时，作答记录 待复核 → 已出分、
 *     回写主观题得分和总分、没拿满分的简答题收进错题本 → 练习已截止且所有答卷都出分时，练习 已截止 → 已出分。
 *     这些在同一个事务里。</li>
 * </ul>
 * AI 关掉时只是没有建议分，复核流程完全一样。
 */
public class ShortAnswerService {

    private final AnswerRecordDao answerDao = new AnswerRecordDao();
    private final SubmissionDao submissionDao = new SubmissionDao();
    private final PracticeDao practiceDao = new PracticeDao();
    private final WrongItemDao wrongItemDao = new WrongItemDao();
    private final PracticeService practiceService = new PracticeService();
    private final AiService aiService = new AiService();

    // ---------- AI 建议分（在 AI 任务线程池里执行） ----------

    /**
     * 给一份简答题答案生成建议分。不是排队中（已处理过、被重复入队）直接返回。
     * 应用关闭时调用被中断，不改状态，下次启动后重新入队。
     */
    public void runAiGrade(long answerId) {
        try {
            AiGradeInput in = answerDao.findForAiGrade(answerId);
            if (in == null || in.aiStatus() != AiStatus.PENDING) {
                return;
            }
            QuestionSnapshot q = in.question();
            BigDecimal full = in.fullScore();
            if (in.answer() == null || in.answer().isBlank()) {
                // 没作答的不用问模型
                answerDao.writeAiSuggestion(answerId, AiStatus.DONE, BigDecimal.ZERO.setScale(1),
                        JsonUtil.toJson(new ShortAnswer.AiComment(List.of(), List.of(), "没有作答")));
                return;
            }
            Map<String, String> vars = Map.of(
                    "stem", q.getStem(),
                    "reference", q.getAnswer(),
                    "full", Scores.format(full),
                    "answer", PromptLoader.untrusted(in.answer()));
            try {
                GradeSuggestion g = aiService.call(AiFeature.GRADE_SHORT, null, vars,
                        content -> AiOutputValidator.parseGrade(content, full));
                String comment = JsonUtil.toJson(new ShortAnswer.AiComment(g.hitPoints(), g.missingPoints(), g.comment()));
                answerDao.writeAiSuggestion(answerId, AiStatus.DONE, g.score(), comment);
            } catch (AiException e) {
                if (Thread.currentThread().isInterrupted()) {
                    return;
                }
                answerDao.writeAiSuggestion(answerId, AiStatus.FAILED, null, null);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("简答题 AI 建议分读写数据库失败", e);
        }
    }

    /** 教师点“生成 AI 建议”（AI 开启前交的卷）或“重新生成”（之前失败了）。 */
    public void retryAi(long answerId, long teacherId) throws SQLException {
        AiService.requireEnabled();
        if (answerDao.retryAi(answerId, teacherId) == 0) {
            throw new BizException("这份答案的 AI 建议已经在生成或已经生成好了，或者已经复核过了");
        }
        AiTaskQueue.kick();
    }

    // ---------- 教师复核 ----------

    /** 复核首页：有待复核答卷的练习。 */
    public List<SubmissionDao.ReviewOverview> overview(long teacherId) throws SQLException {
        return submissionDao.findReviewOverview(teacherId);
    }

    /** 一次练习的复核页：按试卷顺序列出每道简答题和学生的答案。练习必须是自己课程的。 */
    public ReviewPage page(long practiceId, long teacherId) throws SQLException {
        Practice p = practiceService.require(practiceId, teacherId);
        List<PracticeQuestion> shorts = practiceService.questions(practiceId).stream()
                .filter(pq -> pq.getContent() != null && pq.getContent().getType() == QuestionType.SHORT)
                .toList();
        Map<Long, List<ShortAnswer>> byQuestion = answerDao.findShortAnswers(practiceId,
                        shorts.stream().map(PracticeQuestion::getQuestionId).toList())
                .stream().collect(Collectors.groupingBy(ShortAnswer::getQuestionId));
        List<ReviewGroup> groups = shorts.stream()
                .map(pq -> new ReviewGroup(pq, byQuestion.getOrDefault(pq.getQuestionId(), List.of())))
                .toList();
        return new ReviewPage(p, groups);
    }

    /**
     * 给一份简答题答案打分（采纳 AI 建议也走这里，分数就是建议分）。整份答卷出分后不能再改。
     *
     * @return 所在练习 id，复核页跳回用
     */
    public long score(long answerId, long teacherId, String scoreText) {
        long practiceId = TxManager.inTx(() -> {
            LocalDateTime now = LocalDateTime.now();
            ReviewTarget t = answerDao.lockForReview(answerId, teacherId);
            if (t == null) {
                throw BizException.notFound("答案不存在，或者不属于你任教的课程");
            }
            if (t.question().getType() != QuestionType.SHORT) {
                throw new BizException("只有简答题需要复核，客观题交卷时已经自动判分");
            }
            if (t.submissionStatus() != SubmissionStatus.PENDING_REVIEW) {
                throw new BizException(409, "这份答卷的简答题已经全部复核、出分了，不能再改分");
            }
            BigDecimal full = t.fullScore();
            BigDecimal score = parseReviewScore(scoreText, full);
            if (score == null) {
                throw new BizException("分数要在 0 到 " + Scores.format(full) + " 分之间，最多一位小数");
            }
            answerDao.writeReview(answerId, score, score.compareTo(full) == 0, teacherId, now);
            if (answerDao.countUngraded(t.submissionId()) == 0) {
                finish(t, now);
            }
            return t.practiceId();
        });
        // 出分时新收进错题本的题要做错因分析
        AiTaskQueue.kick();
        return practiceId;
    }

    /**
     * 把这次练习里 AI 已给出建议、还没复核的答案全部按建议分打分（spec §5“教师一键采纳”）。
     * 每份一个事务，一份失败（例如刚好被别人改过）不影响其他。
     *
     * @return 采纳了几份
     */
    public int adoptAll(long practiceId, long teacherId) throws SQLException {
        int adopted = 0;
        for (ReviewGroup g : page(practiceId, teacherId).getGroups()) {
            for (ShortAnswer a : g.getAnswers()) {
                if (a.isEditable() && !a.isReviewed() && a.getAiStatus() == AiStatus.DONE && a.getAiScore() != null) {
                    try {
                        score(a.getId(), teacherId, a.getAiScore().toPlainString());
                        adopted++;
                    } catch (BizException e) {
                        // 这份已经出分或被改过，跳过
                    }
                }
            }
        }
        return adopted;
    }

    /** 这份答卷的简答题全部复核完：出分、收错题、看练习能不能出分。 */
    private void finish(ReviewTarget t, LocalDateTime now) throws SQLException {
        Submission s = submissionDao.find(t.practiceId(), t.studentId());
        BigDecimal total = answerDao.sumFinal(t.submissionId());
        BigDecimal objective = s.getObjectiveScore() == null ? BigDecimal.ZERO.setScale(1) : s.getObjectiveScore();
        submissionDao.finishReview(t.submissionId(), total.subtract(objective), total);
        wrongItemDao.recordWrong(t.studentId(), t.courseId(), answerDao.findReviewedWrong(t.submissionId()),
                ReviewSchedule.configured().nextReviewAt(1, now), now, AiConfig.enabled() && AiConfig.autoAnalyze());
        practiceDao.markScoredIfDone(t.practiceId());
    }

    /** 复核分数：0 到满分，最多一位小数，全角数字也认；不合法返回 null。 */
    static BigDecimal parseReviewScore(String text, BigDecimal full) {
        if (text == null) {
            return null;
        }
        String s = text.strip();
        BigDecimal score = s.matches("[0０]+([.．。][0０]*)?") ? BigDecimal.ZERO.setScale(1) : Scores.parse(s);
        return score == null || score.compareTo(full) > 0 ? null : score;
    }

    /** 复核页的内容。 */
    public static class ReviewPage {
        private final Practice practice;
        private final List<ReviewGroup> groups;

        ReviewPage(Practice practice, List<ReviewGroup> groups) {
            this.practice = practice;
            this.groups = groups;
        }

        public Practice getPractice() {
            return practice;
        }

        public List<ReviewGroup> getGroups() {
            return groups;
        }

        public long getUnreviewedCount() {
            return groups.stream().mapToLong(ReviewGroup::getUnreviewedCount).sum();
        }

        /** 还在等 AI 建议的份数。 */
        public long getAiPendingCount() {
            return groups.stream().flatMap(g -> g.getAnswers().stream())
                    .filter(a -> !a.isReviewed() && a.getAiStatus() == AiStatus.PENDING).count();
        }

        /** 可以一键采纳的份数。 */
        public long getAdoptableCount() {
            return groups.stream().flatMap(g -> g.getAnswers().stream())
                    .filter(a -> a.isEditable() && !a.isReviewed() && a.getAiStatus() == AiStatus.DONE).count();
        }
    }

    /** 复核页上的一道简答题和它的所有答案。 */
    public static class ReviewGroup {
        private final PracticeQuestion question;
        private final List<ShortAnswer> answers;

        ReviewGroup(PracticeQuestion question, List<ShortAnswer> answers) {
            this.question = question;
            this.answers = answers;
        }

        public PracticeQuestion getQuestion() {
            return question;
        }

        public List<ShortAnswer> getAnswers() {
            return answers;
        }

        public long getUnreviewedCount() {
            return answers.stream().filter(a -> !a.isReviewed()).count();
        }
    }
}
