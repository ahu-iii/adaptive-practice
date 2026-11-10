package com.blaise.practice.service;

import com.blaise.practice.dao.AnswerRecordDao;
import com.blaise.practice.dao.CourseDao;
import com.blaise.practice.dao.KnowledgePointDao;
import com.blaise.practice.dao.ReviewLogDao;
import com.blaise.practice.dao.WrongItemDao;
import com.blaise.practice.model.Course;
import com.blaise.practice.model.ErrorType;
import com.blaise.practice.model.KnowledgePoint;
import com.blaise.practice.model.KpMastery;
import com.blaise.practice.model.Page;
import com.blaise.practice.model.PaperQuestion;
import com.blaise.practice.model.PracticeQuestion;
import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionSnapshot;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.model.WrongItem;
import com.blaise.practice.model.WrongItemStatus;
import com.blaise.practice.service.GradingRules.Mark;
import com.blaise.practice.util.QuestionCodec;
import com.blaise.practice.util.TxManager;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 学生的错题本、今日复习、知识点掌握度（M4，spec §3.4、§8）。
 * 学生 id 一律由调用方从 Session 取；DAO 的查询都带着它，只读写自己的错题。
 * <p>
 * 答案和解析：这道题还在没截止的练习里（{@link WrongItem#isLocked()}）时一律清掉再交给页面；
 * 今日复习要作答的那道题也先清掉，答完才在结果页显示。
 */
public class WrongBookService {

    public static final int PAGE_SIZE = 10;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("M 月 d 日");

    private final CourseDao courseDao = new CourseDao();
    private final KnowledgePointDao kpDao = new KnowledgePointDao();
    private final WrongItemDao wrongItemDao = new WrongItemDao();
    private final ReviewLogDao reviewLogDao = new ReviewLogDao();
    private final AnswerRecordDao answerDao = new AnswerRecordDao();

    public List<Course> courses(long studentId) throws SQLException {
        return courseDao.findByStudent(studentId);
    }

    /** 筛选用的知识点：课程必须是自己选的，否则别的课程的知识点名字也会被看到。 */
    public List<KnowledgePoint> knowledgePoints(long studentId, Long courseId) throws SQLException {
        if (courseId == null) {
            return List.of();
        }
        requireCourse(studentId, courseId);
        return kpDao.findByCourse(courseId);
    }

    /** 错题本列表。 */
    public Page<WrongItem> list(long studentId, Long courseId, Long kpId, WrongItemStatus status, ErrorType errorType,
                                int page) throws SQLException {
        Page<WrongItem> result = wrongItemDao.findByStudent(studentId, courseId, kpId, status, errorType,
                Math.max(page, 1), PAGE_SIZE, LocalDateTime.now());
        result.getItems().stream().filter(WrongItem::isLocked).forEach(WrongItem::redact);
        attachLastAnswers(studentId, result.getItems());
        return result;
    }

    /** 给每条错题带上“最近一次答错时的答案”，一页一次查询。 */
    private void attachLastAnswers(long studentId, List<WrongItem> items) throws SQLException {
        Map<Long, WrongItemDao.LastWrong> last = wrongItemDao.findLatestWrongAnswers(studentId,
                items.stream().map(WrongItem::getQuestionId).toList());
        for (WrongItem w : items) {
            WrongItemDao.LastWrong l = last.get(w.getQuestionId());
            if (l != null) {
                w.setLastAnswer(lastAnswerOf(w.getQuestion().getType(), l));
            }
        }
    }

    static WrongItem.LastAnswer lastAnswerOf(QuestionType type, WrongItemDao.LastWrong l) {
        String where = switch (l.source()) {
            case "PRACTICE" -> l.practiceTitle() == null ? "练习" : "练习《" + l.practiceTitle() + "》";
            case "REVIEW" -> "今日复习";
            case "DRILL" -> "专项练习";
            default -> "";
        };
        String when = l.at() == null ? where : l.at().format(DateTimeFormatter.ofPattern("MM-dd")) + " · " + where;
        return new WrongItem.LastAnswer(AnswerRules.displayText(type, l.answer()),
                QuestionCodec.answerKeys(l.answer()), when);
    }

    /** 学生手动“我已掌握”（spec §3.4）。 */
    public void markMastered(long id, long studentId) throws SQLException {
        if (wrongItemDao.markMastered(id, studentId) == 0) {
            throw new BizException("这道题已经是已掌握，或者不在你的错题本里");
        }
    }

    // ---------- 今日复习 ----------

    /**
     * 今日复习的队列：到期的错题里，排在最前面、不在未截止练习里的那道就是“下一题”。
     * 下一题的答案和解析先清掉；作答需要的空数等信息在清掉之前算好（{@link PaperQuestion}）。
     */
    public ReviewQueue queue(long studentId) throws SQLException {
        LocalDateTime now = LocalDateTime.now();
        List<WrongItem> due = wrongItemDao.findDue(studentId, now);
        List<WrongItem> ready = due.stream().filter(w -> !w.isLocked()).toList();
        WrongItem next = ready.isEmpty() ? null : ready.get(0);
        PaperQuestion paper = null;
        String reference = null;
        if (next != null) {
            paper = paperOf(next.getQuestion());
            // 简答题没法自动判对错，作答后对照参考答案自评；能走到这里说明题目不在没截止的练习里，参考答案可以给
            if (next.getQuestion().getType() == QuestionType.SHORT) {
                reference = next.getQuestion().getAnswer();
            }
            next.redact();
        }
        return new ReviewQueue(next, paper, reference, ready.size(), due.size() - ready.size(),
                wrongItemDao.findNextReviewAt(studentId, now));
    }

    /** 首页用：今天还要复习几道（不含在未截止练习里的）。 */
    public int dueCount(long studentId) throws SQLException {
        return (int) wrongItemDao.findDue(studentId, LocalDateTime.now()).stream().filter(w -> !w.isLocked()).count();
    }

    /**
     * 提交一次复习（spec §3.4）。答对进入下一阶段，连续答对达标变为已掌握；答错或“不会”阶段重置为 1、错误次数 +1。
     * 在事务里先锁住这条错题再检查是否到期，双击、两个标签页同时提交只算一次。
     *
     * 简答题对照参考答案自评：selfCheck 为 true 表示学生认为自己答对了。
     *
     * @param values    页面提交的原始答案（同作答页）
     * @param giveUp    学生点了“不会，看答案”
     * @param selfCheck 简答题的自评结果，其他题型为 null
     * @return 复习记录 id，结果页用
     */
    public long review(long id, long studentId, List<String> values, boolean giveUp, Boolean selfCheck) {
        return TxManager.inTx(() -> {
            LocalDateTime now = LocalDateTime.now();
            WrongItem w = wrongItemDao.lockOwned(id, studentId, now);
            if (w == null) {
                throw BizException.notFound("这道题不在你的错题本里");
            }
            if (!w.isReviewing() || w.getNextReviewAt() == null || w.getNextReviewAt().isAfter(now)) {
                throw new BizException(409, "这道题今天已经复习过了");
            }
            if (w.isLocked()) {
                throw new BizException(409, "这道题所在的练习还没截止，截止后再复习");
            }
            Question q = w.getQuestion();
            String answer = giveUp ? null : AnswerRules.normalize(paperOf(q), values);
            if (!giveUp && answer == null) {
                throw new BizException("请先作答；不会的话点“不会，看答案”");
            }
            boolean correct;
            if (q.getType() == QuestionType.SHORT) {
                if (!giveUp && selfCheck == null) {
                    throw new BizException("写完答案后对照参考答案，选“我答对了”或“没答对”");
                }
                correct = !giveUp && selfCheck;
            } else {
                Mark mark = answer == null ? null : GradingRules.grade(q.getType(), q.getAnswer(), answer, BigDecimal.ONE);
                correct = mark != null && mark.correct();
            }
            ReviewSchedule.Progress p = ReviewSchedule.configured()
                    .afterReview(w.getReviewStage(), w.getCorrectStreak(), correct, now);
            wrongItemDao.updateProgress(w.getId(), p, !correct, now);
            return reviewLogDao.insert(w.getId(), answer, correct, now);
        });
    }

    /** 复习结果页：这次复习的答案和对错，以及这道题现在的进度。 */
    public ReviewResult result(long logId, long studentId) throws SQLException {
        ReviewLogDao.Log log = reviewLogDao.findOwned(logId, studentId);
        if (log == null) {
            throw BizException.notFound("复习记录不存在");
        }
        WrongItem item = wrongItemDao.findOwned(log.wrongItemId(), studentId, LocalDateTime.now());
        if (item.isLocked()) {
            item.redact();
        }
        return new ReviewResult(log, item);
    }

    // ---------- 掌握度 ----------

    /**
     * 一门课每个知识点的掌握度（公式见 {@link KpMastery}），按知识点树的顺序；没作答过的知识点也列出来（掌握度为空）。
     * 一级知识点这一行汇总它自己和所有子知识点；整门课合计把各知识点直接挂的数相加——一道题只挂在一个知识点上，不会重复。
     */
    public MasteryView mastery(long studentId, long courseId) throws SQLException {
        requireCourse(studentId, courseId);
        return masteryOf(studentId, courseId, kpDao.findByCourse(courseId));
    }

    /**
     * 不校验选课：调用方已经确认过学生属于这门课（教师统计页按选课名单逐个算）。
     * kps 是这门课的知识点（{@code KnowledgePointDao#findByCourse} 的顺序），一门课只查一次。
     */
    MasteryView masteryOf(long studentId, long courseId, List<KnowledgePoint> kps) throws SQLException {
        Map<Long, int[]> latest = KpMastery.tally(answerDao.findAttempts(studentId, courseId));
        Map<Long, Integer> reviewing = wrongItemDao.countReviewingByKp(studentId, courseId);
        List<KpMastery> rows = new ArrayList<>();
        int[] total = new int[3];
        for (KnowledgePoint kp : kps) {
            int[] own = direct(kp.getId(), latest, reviewing);
            add(total, own);
            int[] sum = own.clone();
            if (kp.isTopLevel()) {
                for (KnowledgePoint child : kps) {
                    if (kp.getId().equals(child.getParentId())) {
                        add(sum, direct(child.getId(), latest, reviewing));
                    }
                }
            }
            rows.add(new KpMastery(kp, sum[0], sum[1], sum[2]));
        }
        return new MasteryView(rows, new KpMastery(null, total[0], total[1], total[2]));
    }

    /**
     * 首页用：学生所有课程里掌握度最低的几个薄弱知识点（低于 {@link KpMastery#WEAK}），最弱的排前面。
     * 有子知识点的一级知识点是汇总行，不单独列出，免得和它下面的子知识点重复。
     */
    public List<WeakKp> weakest(long studentId, int limit) throws SQLException {
        List<WeakKp> weak = new ArrayList<>();
        for (Course c : courseDao.findByStudent(studentId)) {
            List<KnowledgePoint> kps = kpDao.findByCourse(c.getId());
            for (KpMastery m : masteryOf(studentId, c.getId(), kps).getRows()) {
                if (m.isWeak() && !hasChildren(m.getKp(), kps)) {
                    weak.add(new WeakKp(c, m));
                }
            }
        }
        weak.sort(Comparator.comparing(w -> w.getMastery().getPercent()));
        return weak.size() > limit ? List.copyOf(weak.subList(0, limit)) : weak;
    }

    static boolean hasChildren(KnowledgePoint kp, List<KnowledgePoint> all) {
        return all.stream().anyMatch(other -> kp.getId().equals(other.getParentId()));
    }

    /** 直接挂在这个知识点上的 [作答过的题数, 最近一次答对的题数, 复习中的题数]。 */
    private static int[] direct(long kpId, Map<Long, int[]> latest, Map<Long, Integer> reviewing) {
        int[] l = latest.getOrDefault(kpId, new int[2]);
        return new int[]{l[0], l[1], reviewing.getOrDefault(kpId, 0)};
    }

    private static void add(int[] into, int[] values) {
        for (int i = 0; i < into.length; i++) {
            into[i] += values[i];
        }
    }

    private void requireCourse(long studentId, long courseId) throws SQLException {
        if (courseDao.findByStudent(studentId).stream().noneMatch(c -> c.getId() == courseId)) {
            throw BizException.notFound("课程不存在，或者你没有选这门课");
        }
    }

    /** 复习时作答用的题：和作答页同一套输入控件和答案整理规则（空数由标准答案决定，所以要在清掉答案之前算）。 */
    static PaperQuestion paperOf(Question q) {
        PracticeQuestion pq = new PracticeQuestion();
        pq.setSeq(1);
        pq.setQuestionId(q.getId());
        pq.setScore(BigDecimal.ONE);
        pq.setContent(QuestionSnapshot.of(q, BigDecimal.ONE));
        return PaperQuestion.of(pq);
    }

    /** 今日复习页的内容。 */
    public static class ReviewQueue {
        private final WrongItem next;
        private final PaperQuestion paper;
        private final String reference;
        private final int remaining;
        private final int lockedCount;
        private final LocalDateTime nextReviewAt;

        ReviewQueue(WrongItem next, PaperQuestion paper, String reference, int remaining, int lockedCount,
                    LocalDateTime nextReviewAt) {
            this.next = next;
            this.paper = paper;
            this.reference = reference;
            this.remaining = remaining;
            this.lockedCount = lockedCount;
            this.nextReviewAt = nextReviewAt;
        }

        /** 下一道要复习的题（答案已清掉）；今天复习完了为 null。 */
        public WrongItem getNext() {
            return next;
        }

        /** 下一道题的作答控件用。 */
        public PaperQuestion getPaper() {
            return paper;
        }

        /** 下一道是简答题时的参考答案（作答后展开对照自评）；其他题型为 null。 */
        public String getReference() {
            return reference;
        }

        /** 今天还剩几道（含下一道）。 */
        public int getRemaining() {
            return remaining;
        }

        /** 到期了、但所在练习还没截止、暂时不能复习的题数。 */
        public int getLockedCount() {
            return lockedCount;
        }

        /** 下一次有题要复习是哪天，例如“10 月 29 日”；没有安排为空串。 */
        public String getNextReviewText() {
            return nextReviewAt == null ? "" : nextReviewAt.format(DAY);
        }
    }

    /** 首页的一条薄弱知识点。普通类 + getter，JSP 的 EL 才读得到。 */
    public static class WeakKp {
        private final Course course;
        private final KpMastery mastery;

        WeakKp(Course course, KpMastery mastery) {
            this.course = course;
            this.mastery = mastery;
        }

        public Course getCourse() {
            return course;
        }

        public KpMastery getMastery() {
            return mastery;
        }
    }

    /** 掌握度页的内容：每个知识点一行，加整门课的合计。 */
    public static class MasteryView {
        private final List<KpMastery> rows;
        private final KpMastery total;

        MasteryView(List<KpMastery> rows, KpMastery total) {
            this.rows = rows;
            this.total = total;
        }

        public List<KpMastery> getRows() {
            return rows;
        }

        public KpMastery getTotal() {
            return total;
        }
    }

    /** 复习结果页的内容。 */
    public static class ReviewResult {
        private final ReviewLogDao.Log log;
        private final WrongItem item;

        ReviewResult(ReviewLogDao.Log log, WrongItem item) {
            this.log = log;
            this.item = item;
        }

        public WrongItem getItem() {
            return item;
        }

        public boolean isCorrect() {
            return log.correct();
        }

        /** 点了“不会，看答案”。 */
        public boolean isGaveUp() {
            return log.answer() == null;
        }

        public String getMyAnswerText() {
            return AnswerRules.displayText(item.getQuestion().getType(), log.answer());
        }

        public Set<String> getChosenKeys() {
            return QuestionCodec.answerKeys(log.answer());
        }

        /** 正确选项（判断题是 T / F）；答案被清掉时为空集合。 */
        public Set<String> getKeyKeys() {
            QuestionType type = item.getQuestion().getType();
            return type.isChoice() || type == QuestionType.JUDGE ? QuestionCodec.answerKeys(item.getQuestion().getAnswer()) : Set.of();
        }

        /** 这次复习后的进度，一句话。 */
        public String getProgressText() {
            if (item.getStatus() == WrongItemStatus.MASTERED) {
                return "连续答对 " + item.getCorrectStreak() + " 次，这道题已掌握，不再安排复习";
            }
            String when = item.getNextReviewText();
            String day = "明天".equals(when) || "今天".equals(when) ? when : when + " ";
            if (!log.correct()) {
                return "这道题回到第 1 阶段，" + day + "再复习";
            }
            return "已连续答对 " + item.getCorrectStreak() + " 次，" + day + "再复习";
        }
    }
}
