package com.blaise.practice.service;

import com.blaise.practice.ai.AiConfig;
import com.blaise.practice.dao.AnswerRecordDao;
import com.blaise.practice.dao.CourseDao;
import com.blaise.practice.dao.DrillRecordDao;
import com.blaise.practice.dao.KnowledgePointDao;
import com.blaise.practice.dao.QuestionDao;
import com.blaise.practice.dao.WrongItemDao;
import com.blaise.practice.model.Course;
import com.blaise.practice.model.DrillSession;
import com.blaise.practice.model.KnowledgePoint;
import com.blaise.practice.model.KpMastery;
import com.blaise.practice.model.PaperQuestion;
import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.service.DrillPicker.Candidate;
import com.blaise.practice.service.DrillPicker.History;
import com.blaise.practice.service.GradingRules.Mark;
import com.blaise.practice.util.Env;
import com.blaise.practice.util.QuestionCodec;
import com.blaise.practice.util.TxManager;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * 专项练习（M6 扩展）：学生在掌握度页对一个知识点发起一轮自测，不依赖 AI。
 * <ul>
 *     <li>抽题：这个知识点（一级知识点连同子知识点）下已启用的客观题，不含还在没截止练习里的题（和错题本 locked 同一条规则）；
 *     顺序见 {@link DrillPicker}；一轮 DRILL_SIZE 道（默认 5），不够就有几道练几道。</li>
 *     <li>判分：和今日复习一样一题一题做，用 {@link GradingRules}；“不会，看答案”算答错。</li>
 *     <li>结果：每题写一条 drill_record，计入掌握度（最近一次作答）；答错走和练习里做错同一条规则进错题本
 *     （第一次收录，或阶段重置为 1、错误次数 +1）。答对不推进错题的复习进度，复习只在今日复习里推进。</li>
 * </ul>
 * 学生 id 一律由调用方从 Session 取。
 */
public class DrillService {

    public static final int SIZE = Math.max(1, Env.getInt("DRILL_SIZE", 5));

    private static final Random RANDOM = new SecureRandom();

    private final CourseDao courseDao = new CourseDao();
    private final KnowledgePointDao kpDao = new KnowledgePointDao();
    private final QuestionDao questionDao = new QuestionDao();
    private final WrongItemDao wrongItemDao = new WrongItemDao();
    private final AnswerRecordDao answerDao = new AnswerRecordDao();
    private final DrillRecordDao drillDao = new DrillRecordDao();

    /** 掌握度页：每个知识点能练几道题，一级知识点含子知识点。调用方已确认学生选了这门课。 */
    public Map<Long, Integer> availableByKp(long courseId, List<KnowledgePoint> kps) throws SQLException {
        Map<Long, Integer> direct = questionDao.countDrillableByKp(courseId, LocalDateTime.now());
        Map<Long, Integer> result = new HashMap<>();
        for (KnowledgePoint kp : kps) {
            int n = direct.getOrDefault(kp.getId(), 0);
            if (kp.isTopLevel()) {
                for (KnowledgePoint child : kps) {
                    if (kp.getId().equals(child.getParentId())) {
                        n += direct.getOrDefault(child.getId(), 0);
                    }
                }
            }
            result.put(kp.getId(), n);
        }
        return result;
    }

    /** 开始前的说明页：能练几道、这一轮出几道。 */
    public Preview preview(long studentId, long courseId, long kpId) throws SQLException {
        Course course = requireCourse(studentId, courseId);
        KnowledgePoint kp = requireKp(courseId, kpId);
        int available = questionDao.findDrillable(courseId, kpId, LocalDateTime.now()).size();
        return new Preview(course, kp, available, Math.min(SIZE, available));
    }

    /** 按规则抽题，开始新的一轮。 */
    public DrillSession start(long studentId, long courseId, long kpId) throws SQLException {
        Course course = requireCourse(studentId, courseId);
        KnowledgePoint kp = requireKp(courseId, kpId);
        Map<Long, Integer> pool = questionDao.findDrillable(courseId, kpId, LocalDateTime.now());
        if (pool.isEmpty()) {
            throw new BizException("“" + kp.getName() + "”现在没有能练的题：要么还没有客观题，要么题目都在还没截止的练习里");
        }
        Map<Long, KpMastery.Attempt> latest = KpMastery.latest(answerDao.findAttempts(studentId, courseId));
        Set<Long> wrong = wrongItemDao.findQuestionIds(studentId, courseId);
        List<Candidate> candidates = new ArrayList<>();
        pool.forEach((id, difficulty) -> {
            KpMastery.Attempt last = latest.get(id);
            History history = wrong.contains(id) ? History.WRONG : last != null ? History.DONE : History.NEW;
            candidates.add(new Candidate(id, difficulty, history, last != null && last.correct()));
        });
        return new DrillSession(courseId, course.getName(), kpId, kp.getName(),
                DrillPicker.pick(candidates, SIZE, RANDOM));
    }

    /**
     * 当前要做的题（答案和解析已清掉）。开练之后被放进没截止练习、或被停用的题直接跳过。
     * 做完了返回 null。
     */
    public Current current(DrillSession s) throws SQLException {
        synchronized (s) {
            while (!s.isFinished()) {
                long id = s.getCurrentQuestionId();
                if (questionDao.isDrillable(id, LocalDateTime.now())) {
                    Question q = questionDao.findById(id);
                    PaperQuestion paper = WrongBookService.paperOf(q);
                    q.setAnswer(null);
                    q.setAnalysis(null);
                    return new Current(q, paper);
                }
                s.skip();
            }
            return null;
        }
    }

    /**
     * 提交当前这道题。对会话加锁：双击、两个标签页同时提交，只有第一次算数，后来的拿到 409。
     *
     * @param values 页面提交的原始答案（同作答页）
     * @param giveUp 学生点了“不会，看答案”
     * @return 专项练习记录 id，结果页用
     */
    public long answer(DrillSession s, long studentId, long questionId, List<String> values, boolean giveUp)
            throws SQLException {
        boolean analyze;
        long recordId;
        synchronized (s) {
            Long current = s.getCurrentQuestionId();
            if (current == null || current != questionId) {
                throw new BizException(409, "这道题已经提交过了");
            }
            LocalDateTime now = LocalDateTime.now();
            if (!questionDao.isDrillable(questionId, now)) {
                s.skip();
                throw new BizException(409, "这道题刚被放进还没截止的练习（或被老师停用），先跳过");
            }
            Question q = questionDao.findById(questionId);
            String answer = giveUp ? null : AnswerRules.normalize(WrongBookService.paperOf(q), values);
            if (!giveUp && answer == null) {
                throw new BizException("请先作答；不会的话点“不会，看答案”");
            }
            Mark mark = answer == null ? null : GradingRules.grade(q.getType(), q.getAnswer(), answer, BigDecimal.ONE);
            boolean correct = mark != null && mark.correct();
            analyze = !correct && AiConfig.enabled() && AiConfig.autoAnalyze();
            recordId = TxManager.inTx(() -> {
                long id = drillDao.insert(studentId, s.getCourseId(), s.getKpId(), questionId, answer, correct, now);
                if (!correct) {
                    wrongItemDao.recordWrong(studentId, s.getCourseId(), List.of(questionId),
                            ReviewSchedule.configured().nextReviewAt(1, now), now, analyze);
                }
                return id;
            });
            s.record(correct);
        }
        // 事务提交后才把错因分析交给线程池，AI 调用不进事务（spec §4）
        if (analyze) {
            AiTaskQueue.kick();
        }
        return recordId;
    }

    /** 上一题的批改结果。题目此刻在没截止的练习里时不给答案和解析。 */
    public Result result(long recordId, long studentId) throws SQLException {
        DrillRecordDao.Record record = drillDao.findOwned(recordId, studentId);
        if (record == null) {
            throw BizException.notFound("专项练习记录不存在");
        }
        Question q = questionDao.findById(record.questionId());
        boolean revealed = !questionDao.isInOpenPractice(q.getId(), LocalDateTime.now());
        if (!revealed) {
            q.setAnswer(null);
            q.setAnalysis(null);
        }
        return new Result(record, q, revealed);
    }

    /** 本轮小结：每道题的题干和对错（被跳过的题对错为 null）。 */
    public List<SummaryItem> summary(DrillSession s) throws SQLException {
        List<SummaryItem> items = new ArrayList<>();
        List<Boolean> results = s.getResults();
        for (int i = 0; i < s.getTotal(); i++) {
            Question q = questionDao.findById(s.getQuestionIds().get(i));
            items.add(new SummaryItem(i + 1, q.getType(), q.getStem(), results.get(i)));
        }
        return items;
    }

    private Course requireCourse(long studentId, long courseId) throws SQLException {
        return courseDao.findByStudent(studentId).stream().filter(c -> c.getId() == courseId).findFirst()
                .orElseThrow(() -> BizException.notFound("课程不存在，或者你没有选这门课"));
    }

    private KnowledgePoint requireKp(long courseId, long kpId) throws SQLException {
        return kpDao.findByCourse(courseId).stream().filter(k -> k.getId() == kpId).findFirst()
                .orElseThrow(() -> BizException.notFound("这门课里没有这个知识点"));
    }

    /** 开始前的说明。 */
    public static class Preview {
        private final Course course;
        private final KnowledgePoint kp;
        private final int available;
        private final int size;

        Preview(Course course, KnowledgePoint kp, int available, int size) {
            this.course = course;
            this.kp = kp;
            this.available = available;
            this.size = size;
        }

        public Course getCourse() {
            return course;
        }

        public KnowledgePoint getKp() {
            return kp;
        }

        /** 这个知识点下能练的题数。 */
        public int getAvailable() {
            return available;
        }

        /** 这一轮出几道。 */
        public int getSize() {
            return size;
        }

        /** 不够一整轮。 */
        public boolean isPartial() {
            return available < SIZE;
        }

        public int getFullSize() {
            return SIZE;
        }
    }

    /** 当前要做的题。 */
    public static class Current {
        private final Question question;
        private final PaperQuestion paper;

        Current(Question question, PaperQuestion paper) {
            this.question = question;
            this.paper = paper;
        }

        public Question getQuestion() {
            return question;
        }

        public PaperQuestion getPaper() {
            return paper;
        }
    }

    /** 一题的批改结果（和今日复习的结果页同一套显示）。 */
    public static class Result {
        private final DrillRecordDao.Record record;
        private final Question question;
        private final boolean revealed;

        Result(DrillRecordDao.Record record, Question question, boolean revealed) {
            this.record = record;
            this.question = question;
            this.revealed = revealed;
        }

        public Question getQuestion() {
            return question;
        }

        public boolean isCorrect() {
            return record.correct();
        }

        public boolean isGaveUp() {
            return record.answer() == null;
        }

        /** 能不能显示正确答案和解析。 */
        public boolean isRevealed() {
            return revealed;
        }

        public String getMyAnswerText() {
            return AnswerRules.displayText(question.getType(), record.answer());
        }

        public Set<String> getChosenKeys() {
            return QuestionCodec.answerKeys(record.answer());
        }

        public Set<String> getKeyKeys() {
            QuestionType type = question.getType();
            return type.isChoice() || type == QuestionType.JUDGE ? QuestionCodec.answerKeys(question.getAnswer()) : Set.of();
        }
    }

    /** 小结里的一行。correct 为 null 表示跳过了。 */
    public static class SummaryItem {
        private final int seq;
        private final QuestionType type;
        private final String stem;
        private final Boolean correct;

        SummaryItem(int seq, QuestionType type, String stem, Boolean correct) {
            this.seq = seq;
            this.type = type;
            this.stem = stem;
            this.correct = correct;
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

        public Boolean getCorrect() {
            return correct;
        }
    }
}
