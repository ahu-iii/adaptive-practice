package com.blaise.practice.service;

import com.blaise.practice.dao.AnswerRecordDao;
import com.blaise.practice.dao.CourseDao;
import com.blaise.practice.dao.PracticeDao;
import com.blaise.practice.dao.PracticeQuestionDao;
import com.blaise.practice.dao.SubmissionDao;
import com.blaise.practice.model.Course;
import com.blaise.practice.model.PaperQuestion;
import com.blaise.practice.model.Practice;
import com.blaise.practice.model.PracticeStatus;
import com.blaise.practice.model.Submission;
import com.blaise.practice.model.SubmissionStatus;
import com.blaise.practice.util.TxManager;

import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 学生作答：我的课程、练习列表、开始作答、作答页、自动保存。
 * 学生 id 一律由调用方从 Session 取；每个查询都带着它做归属校验（只看自己选的课、自己的作答记录）。
 * 题目只读试卷快照，给学生的对象是不含答案和解析的 {@link PaperQuestion}。
 */
public class AnswerService {

    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    private final CourseDao courseDao = new CourseDao();
    private final PracticeDao practiceDao = new PracticeDao();
    private final PracticeQuestionDao pqDao = new PracticeQuestionDao();
    private final SubmissionDao submissionDao = new SubmissionDao();
    private final AnswerRecordDao answerDao = new AnswerRecordDao();

    /** 我的课程，带上每门课能看到几次练习、现在有几次可以作答。 */
    public List<Course> courses(long studentId) throws SQLException {
        List<Course> courses = courseDao.findByStudent(studentId);
        Map<Long, List<Practice>> byCourse = practiceDao.findForStudent(studentId, null).stream()
                .collect(Collectors.groupingBy(Practice::getCourseId));
        LocalDateTime now = LocalDateTime.now();
        for (Course c : courses) {
            List<Practice> list = byCourse.getOrDefault(c.getId(), List.of());
            c.setPracticeCount(list.size());
            c.setOpenPracticeCount((int) list.stream().filter(p -> p.openAt(now)).count());
        }
        return courses;
    }

    /** 练习列表；按课程筛选时课程必须是自己选的。 */
    public List<Practice> practices(long studentId, Long courseId) throws SQLException {
        if (courseId != null && courseDao.findByStudent(studentId).stream().noneMatch(c -> c.getId() == courseId.longValue())) {
            throw BizException.notFound("课程不存在，或者你没有选这门课");
        }
        return practiceDao.findForStudent(studentId, courseId);
    }

    /** 首页“进行中的练习”：现在可以作答、还没交卷的。 */
    public List<Practice> openPractices(long studentId) throws SQLException {
        LocalDateTime now = LocalDateTime.now();
        return practiceDao.findForStudent(studentId, null).stream()
                .filter(p -> p.openAt(now))
                .filter(p -> p.getMyStatus() == null || p.getMyStatus() == SubmissionStatus.IN_PROGRESS)
                .toList();
    }

    /**
     * 开始作答（spec §3.3）：练习已发布、在作答时间内，就插入一条作答中的记录。
     * 先对练习加共享锁，和教师“撤回”互斥（见 {@link PracticeDao#lockForStart}）；
     * 已经开始过的直接返回，重复点“开始”、两个标签页同时点都只有一条记录。
     */
    public void start(long practiceId, long studentId) {
        TxManager.inTx(() -> {
            Practice p = practiceDao.lockForStart(practiceId, studentId);
            if (p == null) {
                throw BizException.notFound("练习不存在，或者你没有选这门课");
            }
            if (submissionDao.find(practiceId, studentId) != null) {
                return null;
            }
            LocalDateTime now = LocalDateTime.now();
            if (p.getStatus() == PracticeStatus.DRAFT) {
                throw BizException.notFound("老师已经撤回了这次练习，请等重新发布后再作答");
            }
            if (p.getStatus() != PracticeStatus.PUBLISHED || !now.isBefore(p.getEndAt())) {
                throw new BizException("练习已经截止，不能再开始作答");
            }
            if (now.isBefore(p.getStartAt())) {
                throw new BizException("练习还没开始，" + p.getStartAt().format(SHORT) + " 开放作答");
            }
            submissionDao.insertIfAbsent(practiceId, studentId, now);
            return null;
        });
    }

    /**
     * 作答页需要的全部内容：练习、自己的作答记录、试卷（不含答案）和已保存的答案。
     * 还没开始作答的不进作答页（400，调用方跳回列表）；已经交卷的抛 409，调用方跳到成绩页。
     */
    public Sheet sheet(long practiceId, long studentId) throws SQLException {
        Practice p = practiceDao.findVisibleToStudent(practiceId, studentId);
        if (p == null) {
            throw BizException.notFound("练习不存在，或者你没有选这门课");
        }
        Submission s = submissionDao.find(practiceId, studentId);
        if (s == null) {
            throw new BizException("你还没有开始这次练习，请先在练习列表里点“开始作答”");
        }
        if (!s.isInProgress()) {
            throw new BizException(409, "你已经交卷了，答案不能再修改");
        }
        List<PaperQuestion> questions = paper(practiceId);
        Map<Long, String> saved = answerDao.findAnswers(s.getId());
        for (PaperQuestion q : questions) {
            q.setAnswer(saved.get(q.getQuestionId()));
        }
        return new Sheet(p, s, questions, LocalDateTime.now());
    }

    /**
     * 自动保存（spec §4）：upsert 每题答案，只在作答中、截止时间之前允许。
     * 先整理答案（不合法的整批拒绝），再在事务里锁住自己的作答记录检查状态后写入，和交卷互斥。
     *
     * @param raw questionId → 页面提交的原始值
     * @return 实际保存的题数
     */
    public int save(long practiceId, long studentId, Map<Long, List<String>> raw) throws SQLException {
        if (raw.isEmpty()) {
            return 0;
        }
        // 先确认是自己开始过的练习再读试卷，别人练习的题目不参与任何校验
        if (submissionDao.find(practiceId, studentId) == null) {
            throw BizException.notFound("你还没有开始这次练习，不能保存答案");
        }
        Map<Long, PaperQuestion> byId = paper(practiceId).stream()
                .collect(Collectors.toMap(PaperQuestion::getQuestionId, Function.identity()));
        Map<Long, String> answers = new LinkedHashMap<>();
        for (Map.Entry<Long, List<String>> e : raw.entrySet()) {
            PaperQuestion q = byId.get(e.getKey());
            if (q == null) {
                throw new BizException("答案里有不属于这份试卷的题，请刷新页面后重新作答");
            }
            answers.put(e.getKey(), AnswerRules.normalize(q, e.getValue()));
        }
        return TxManager.inTx(() -> {
            SubmissionDao.Locked lock = submissionDao.lockForAnswer(practiceId, studentId);
            if (lock == null) {
                throw BizException.notFound("你还没有开始这次练习，不能保存答案");
            }
            if (lock.status() != SubmissionStatus.IN_PROGRESS) {
                throw new BizException(409, "你已经交卷了，答案不能再修改");
            }
            if (!LocalDateTime.now().isBefore(lock.endAt())) {
                throw new BizException(409, "已到截止时间，答案不能再修改，系统会自动交卷");
            }
            answerDao.upsertAnswers(lock.id(), answers);
            return answers.size();
        });
    }

    /** 已发布练习的试卷一定有快照（发布时写入，有人开始作答后不能撤回），只取学生能看的部分。 */
    private List<PaperQuestion> paper(long practiceId) throws SQLException {
        return pqDao.findByPractice(practiceId).stream().map(PaperQuestion::of).toList();
    }

    /** 作答页的内容。普通类 + getter，JSP 的 EL 才读得到。 */
    public static class Sheet {
        private final Practice practice;
        private final Submission submission;
        private final List<PaperQuestion> questions;
        private final long remainingSeconds;
        private final boolean editable;

        Sheet(Practice practice, Submission submission, List<PaperQuestion> questions, LocalDateTime now) {
            this.practice = practice;
            this.submission = submission;
            this.questions = questions;
            // 剩余秒数由服务器算好交给页面倒计时，不依赖浏览器时钟和时区
            this.remainingSeconds = Math.max(0, Duration.between(now, practice.getEndAt()).getSeconds());
            this.editable = submission.isInProgress() && practice.openAt(now);
        }

        public Practice getPractice() {
            return practice;
        }

        public Submission getSubmission() {
            return submission;
        }

        public List<PaperQuestion> getQuestions() {
            return questions;
        }

        public long getRemainingSeconds() {
            return remainingSeconds;
        }

        /** 作答中且没过截止时间才能改答案；过了截止时间、定时任务还没来得及收卷时只读。 */
        public boolean isEditable() {
            return editable;
        }

        public long getAnsweredCount() {
            return questions.stream().filter(PaperQuestion::isAnswered).count();
        }
    }
}
