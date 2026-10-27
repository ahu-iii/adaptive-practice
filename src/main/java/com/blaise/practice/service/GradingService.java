package com.blaise.practice.service;

import com.blaise.practice.dao.AnswerRecordDao;
import com.blaise.practice.dao.AnswerRecordDao.Grade;
import com.blaise.practice.dao.AnswerRecordDao.Graded;
import com.blaise.practice.dao.PracticeDao;
import com.blaise.practice.dao.PracticeQuestionDao;
import com.blaise.practice.dao.SubmissionDao;
import com.blaise.practice.dao.WrongItemDao;
import com.blaise.practice.model.PaperQuestion;
import com.blaise.practice.model.Practice;
import com.blaise.practice.model.PracticeQuestion;
import com.blaise.practice.model.QuestionOption;
import com.blaise.practice.model.QuestionSnapshot;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.model.Submission;
import com.blaise.practice.model.SubmissionStatus;
import com.blaise.practice.service.GradingRules.Mark;
import com.blaise.practice.util.QuestionCodec;
import com.blaise.practice.util.Scores;
import com.blaise.practice.util.TxManager;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 交卷与判分（spec §3.3、§4），以及学生的成绩页。
 * <p>
 * 判分事务：改状态（带状态条件，只成功一次）→ 每道客观题写得分 → 做错的题收进错题本 → 回写总分，
 * 全部在同一个 {@link TxManager#inTx} 里，任何一步失败整体回滚、答卷回到作答中。
 * 定时自动交卷（{@link DeadlineJob}）复用同一个判分方法。
 */
public class GradingService {

    private final PracticeDao practiceDao = new PracticeDao();
    private final PracticeQuestionDao pqDao = new PracticeQuestionDao();
    private final SubmissionDao submissionDao = new SubmissionDao();
    private final AnswerRecordDao answerDao = new AnswerRecordDao();
    private final WrongItemDao wrongItemDao = new WrongItemDao();

    /**
     * 学生交卷。已经交过（双击、两个标签页同时交、和自动交卷撞车）或已到截止时间都抛 409，
     * 作答页收到 409 就锁定页面、跳到成绩页。
     */
    public void submit(long practiceId, long studentId) throws SQLException {
        // 这两次读放在事务外：事务里第一次普通 SELECT 会定下快照，
        // 判分读答案必须在交卷的 UPDATE 拿到行锁之后定快照，才看得到排在前面的那次自动保存
        Practice p = practiceDao.findVisibleToStudent(practiceId, studentId);
        if (p == null) {
            throw BizException.notFound("练习不存在，或者你没有选这门课");
        }
        Submission s = submissionDao.find(practiceId, studentId);
        if (s == null) {
            throw BizException.notFound("你还没有开始这次练习，不能交卷");
        }
        LocalDateTime now = LocalDateTime.now();
        if (s.isInProgress() && !now.isBefore(p.getEndAt())) {
            throw new BizException(409, "已到截止时间，系统会在一分钟内自动交卷，请稍后查看成绩");
        }
        TxManager.inTx(() -> {
            if (submissionDao.markSubmitted(s.getId(), studentId, now, false) == 0) {
                throw new BizException(409, "这份答卷已经交过了，不能重复交卷");
            }
            grade(s.getId(), studentId, practiceId, p.getCourseId(), now);
            return null;
        });
    }

    /**
     * 截止时自动交卷（定时任务调用），和学生手动交卷走同一个判分方法，auto_submitted = 1。
     * 学生恰好在同一时刻手动交卷时，带状态条件的 UPDATE 只让一方成功，另一方返回 false / 409。
     *
     * @return true 表示这次交卷并判分了；false 表示已经交过
     */
    public boolean autoSubmit(SubmissionDao.Overdue s, LocalDateTime now) {
        return TxManager.inTx(() -> {
            if (submissionDao.markSubmitted(s.id(), s.studentId(), now, true) == 0) {
                return false;
            }
            grade(s.id(), s.studentId(), s.practiceId(), s.courseId(), now);
            return true;
        });
    }

    /**
     * 判分，调用方已在同一个事务里把作答记录改成已交卷。题目、答案和分值都取自试卷快照。
     * 学生没作答的题算答错、0 分，也收进错题本；简答题不自动判，整份答卷进入待复核。
     */
    void grade(long submissionId, long studentId, long practiceId, long courseId, LocalDateTime now) throws SQLException {
        List<PracticeQuestion> paper = pqDao.findByPractice(practiceId);
        Map<Long, String> answers = answerDao.findAnswers(submissionId);
        List<Grade> grades = new ArrayList<>();
        List<Long> wrong = new ArrayList<>();
        BigDecimal objective = BigDecimal.ZERO.setScale(1);
        boolean needsReview = false;
        for (PracticeQuestion pq : paper) {
            QuestionSnapshot q = pq.getContent();
            Mark mark = GradingRules.grade(q.getType(), q.getAnswer(), answers.get(pq.getQuestionId()), pq.getScore());
            if (mark == null) {
                needsReview = true;
                grades.add(new Grade(pq.getQuestionId(), null, null));
                continue;
            }
            grades.add(new Grade(pq.getQuestionId(), mark.correct(), mark.score()));
            objective = objective.add(mark.score());
            if (!mark.correct()) {
                wrong.add(pq.getQuestionId());
            }
        }
        answerDao.writeGrades(submissionId, grades);
        wrongItemDao.recordWrong(studentId, courseId, wrong, ReviewSchedule.configured().nextReviewAt(1, now), now);
        submissionDao.writeScores(submissionId,
                needsReview ? SubmissionStatus.PENDING_REVIEW : SubmissionStatus.GRADED,
                objective, needsReview ? null : objective);
    }

    /**
     * 成绩页。截止前只给得分和学生自己的答案，<b>标准答案、解析和每题对错都不带出去</b>（spec §2：接口层就拦住，
     * 不靠 JSP 隐藏）——判断题的对错就等于答案，截止前还有同学在作答。截止后全部公开。
     * 还没开始、还在作答中的抛 400，由调用方跳回列表或作答页。
     */
    public Report report(long practiceId, long studentId) throws SQLException {
        Practice p = practiceDao.findVisibleToStudent(practiceId, studentId);
        if (p == null) {
            throw BizException.notFound("练习不存在，或者你没有选这门课");
        }
        Submission s = submissionDao.find(practiceId, studentId);
        if (s == null) {
            throw new BizException("你还没有开始这次练习，没有成绩可看");
        }
        if (s.isInProgress()) {
            throw new BizException("你还没有交卷，交卷后才能看成绩");
        }
        boolean revealed = !LocalDateTime.now().isBefore(p.getEndAt());
        Map<Long, Graded> records = answerDao.findGraded(s.getId());
        List<ReportItem> items = pqDao.findByPractice(practiceId).stream()
                .map(pq -> new ReportItem(pq, records.get(pq.getQuestionId()), revealed))
                .toList();
        return new Report(p, s, items, revealed);
    }

    /** 成绩页的内容。普通类 + getter，JSP 的 EL 才读得到。 */
    public static class Report {
        private final Practice practice;
        private final Submission submission;
        private final List<ReportItem> items;
        private final boolean revealed;

        Report(Practice practice, Submission submission, List<ReportItem> items, boolean revealed) {
            this.practice = practice;
            this.submission = submission;
            this.items = items;
            this.revealed = revealed;
        }

        public Practice getPractice() {
            return practice;
        }

        public Submission getSubmission() {
            return submission;
        }

        public List<ReportItem> getItems() {
            return items;
        }

        /** 截止了没有：截止后才有每题对错、标准答案和解析。 */
        public boolean isRevealed() {
            return revealed;
        }

        public long getCorrectCount() {
            return items.stream().filter(i -> Boolean.TRUE.equals(i.getCorrect())).count();
        }

        public long getWrongCount() {
            return items.stream().filter(i -> Boolean.FALSE.equals(i.getCorrect())).count();
        }

        public long getPendingCount() {
            return items.stream().filter(ReportItem::isPending).count();
        }

        public long getUnansweredCount() {
            return items.stream().filter(i -> i.getMyAnswer() == null).count();
        }
    }

    /**
     * 成绩页的一道题。revealed 为 false 时，correct、gotScore、answerKey、analysis 一律为 null，
     * 由构造方法保证，JSP 拿不到截止前不该看的内容。
     */
    public static class ReportItem {
        private final int seq;
        private final QuestionType type;
        private final String stem;
        private final List<QuestionOption> options;
        private final BigDecimal score;
        private final String myAnswer;
        private final Boolean correct;
        private final BigDecimal gotScore;
        private final String answerKey;
        private final String answerKeyText;
        private final String analysis;
        private final boolean pending;

        ReportItem(PracticeQuestion pq, Graded record, boolean revealed) {
            QuestionSnapshot q = pq.getContent();
            this.seq = pq.getSeq();
            this.type = q.getType();
            this.stem = q.getStem();
            this.options = q.getType().isChoice() ? q.getOptions() : List.of();
            this.score = pq.getScore();
            this.myAnswer = record == null ? null : record.answer();
            this.pending = q.getType() == QuestionType.SHORT && (record == null || record.score() == null);
            this.correct = revealed && record != null ? record.correct() : null;
            this.gotScore = revealed && record != null ? record.score() : null;
            this.answerKey = revealed ? q.getAnswer() : null;
            this.answerKeyText = revealed ? q.getAnswerText() : null;
            this.analysis = revealed ? q.getAnalysis() : null;
        }

        /** 学生的答案，显示用：判断题写“对 / 错”，填空每空用“；”隔开，没填的空写“（空）”。 */
        public String getMyAnswerText() {
            if (myAnswer == null) {
                return "";
            }
            return switch (type) {
                case JUDGE -> "T".equals(myAnswer) ? "对" : "F".equals(myAnswer) ? "错" : myAnswer;
                case BLANK -> PaperQuestion.parseBlankAnswers(myAnswer).stream()
                        .map(b -> b == null || b.isBlank() ? "（空）" : b)
                        .collect(Collectors.joining("；"));
                default -> myAnswer;
            };
        }

        /** 学生选了的选项（判断题是 T / F）。 */
        public Set<String> getChosenKeys() {
            return QuestionCodec.answerKeys(myAnswer);
        }

        /** 正确选项；截止前为空集合。 */
        public Set<String> getKeyKeys() {
            return type.isChoice() || type == QuestionType.JUDGE ? QuestionCodec.answerKeys(answerKey) : Set.of();
        }

        /** 部分得分（多选少选、填空对了几空）。 */
        public boolean isPartial() {
            return Boolean.FALSE.equals(correct) && gotScore != null && gotScore.signum() > 0;
        }

        public String getScoreText() {
            return Scores.format(score);
        }

        public String getGotScoreText() {
            return Scores.format(gotScore);
        }

        public int getSeq() {
            return seq;
        }

        public QuestionType getType() {
            return type;
        }

        public String getStem() {
            return stem;
        }

        public List<QuestionOption> getOptions() {
            return options;
        }

        public String getMyAnswer() {
            return myAnswer;
        }

        public Boolean getCorrect() {
            return correct;
        }

        public String getAnswerKeyText() {
            return answerKeyText;
        }

        public String getAnalysis() {
            return analysis;
        }

        /** 简答题还在等教师复核。 */
        public boolean isPending() {
            return pending;
        }
    }
}
