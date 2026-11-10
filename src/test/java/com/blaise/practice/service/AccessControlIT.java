package com.blaise.practice.service;

import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionStatus;
import com.blaise.practice.service.GradingService.Report;
import com.blaise.practice.service.GradingService.ReportItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 第二层权限：数据归属（spec §2），以及截止前不带出答案、试卷快照（spec §3.1）。 */
class AccessControlIT extends DbIntegration {

    private static void assertNotFound(Executable action) {
        assertEquals(404, assertThrows(BizException.class, action).getHttpStatus(),
                "越权一律 404：不告诉对方这条数据存在");
    }

    @Test
    @DisplayName("教师乙看、改、停用、删除教师甲的题：都是 404，题目原样不动")
    void teacherCannotTouchAnotherTeachersQuestion() throws Exception {
        assertNotFound(() -> questionService.require(Q_SINGLE, TEACHER_B));
        assertNotFound(() -> questionService.changeStatus(Q_SINGLE, TEACHER_B, QuestionStatus.DISABLED));
        assertNotFound(() -> questionService.delete(Q_SINGLE, TEACHER_B));
        // 拿自己的题改个 id 提交，想盖掉别人的题
        Question forged = questionService.require(Q_OF_B, TEACHER_B);
        forged.setId(Q_SINGLE);
        forged.setStem("被教师乙改过");
        assertNotFound(() -> questionService.save(forged, TEACHER_B));

        assertEquals("单选题", one("SELECT stem FROM question WHERE id = ?", Q_SINGLE));
        assertEquals("ENABLED", one("SELECT status FROM question WHERE id = ?", Q_SINGLE));
    }

    @Test
    @DisplayName("教师乙看、撤回教师甲的练习是 404；把甲的题加进自己的试卷，一道也加不进去")
    void teacherCannotTouchAnotherTeachersPractice() throws Exception {
        assertNotFound(() -> practiceService.require(practiceId, TEACHER_B));
        assertNotFound(() -> practiceService.withdraw(practiceId, TEACHER_B));
        assertEquals("PUBLISHED", one("SELECT status FROM practice WHERE id = ?", practiceId));

        com.blaise.practice.model.Practice draft = new com.blaise.practice.model.Practice();
        draft.setCourseId(COURSE_B);
        draft.setTitle("教师乙的草稿");
        draft.setStartAt(java.time.LocalDateTime.now());
        draft.setEndAt(java.time.LocalDateTime.now().plusDays(1));
        long draftId = practiceService.create(draft, TEACHER_B);
        assertEquals(1, practiceService.addQuestions(draftId, TEACHER_B, List.of(Q_SINGLE, Q_OF_B)),
                "只有自己课程的那道题加进去了");
        assertEquals(0, count("SELECT COUNT(*) FROM practice_question WHERE practice_id = ? AND question_id = ?",
                draftId, Q_SINGLE));
    }

    @Test
    @DisplayName("没选这门课的学生开始作答、交卷、看成绩：都是 404，不留下任何记录")
    void studentOutsideTheCourseSeesNothing() throws Exception {
        assertNotFound(() -> answerService.start(practiceId, OUTSIDER));
        assertNotFound(() -> answerService.sheet(practiceId, OUTSIDER));
        assertNotFound(() -> gradingService.submit(practiceId, OUTSIDER));
        assertNotFound(() -> gradingService.report(practiceId, OUTSIDER));
        assertEquals(0, count("SELECT COUNT(*) FROM submission WHERE student_id = ?", OUTSIDER));
    }

    @Test
    @DisplayName("学生一交卷后，学生二拿不到他的成绩，也不能替他保存答案")
    void studentCannotReachAnotherStudentsSubmission() throws Exception {
        startAndAnswer(STUDENT_1);

        // 学生 2 选了课但没开始：当前用户 id 只从 Session 来，查到的只会是自己的（不存在的）作答记录
        assertEquals(400, assertThrows(BizException.class,
                () -> gradingService.report(practiceId, STUDENT_2)).getHttpStatus());
        assertNotFound(() -> answerService.save(practiceId, STUDENT_2, java.util.Map.of(Q_JUDGE, List.of("T"))));
        assertNotFound(() -> gradingService.submit(practiceId, STUDENT_2));
        assertEquals("F", one("SELECT answer FROM answer_record WHERE question_id = ?", Q_JUDGE));
        assertEquals("IN_PROGRESS", submissionStatus(STUDENT_1));
    }

    @Test
    @DisplayName("截止前的成绩页数据里没有标准答案、解析和每题对错；截止后才有")
    void reportHidesAnswersUntilDeadline() throws Exception {
        startAndAnswer(STUDENT_1);
        gradingService.submit(practiceId, STUDENT_1);

        Report before = gradingService.report(practiceId, STUDENT_1);
        assertFalse(before.isRevealed());
        for (ReportItem item : before.getItems()) {
            assertNull(item.getAnswerKeyText(), "第 " + item.getSeq() + " 题带出了标准答案");
            assertNull(item.getAnalysis(), "第 " + item.getSeq() + " 题带出了解析");
            assertNull(item.getCorrect(), "第 " + item.getSeq() + " 题带出了对错（判断题的对错就等于答案）");
            assertTrue(item.getKeyKeys().isEmpty());
            assertNotNull(item.getMyAnswer(), "自己的答案可以看");
        }
        assertEquals(0, before.getCorrectCount() + before.getWrongCount());

        passDeadline();

        Report after = gradingService.report(practiceId, STUDENT_1);
        assertTrue(after.isRevealed());
        assertEquals(1, after.getCorrectCount());
        assertEquals(2, after.getWrongCount());
        for (ReportItem item : after.getItems()) {
            assertNotNull(item.getAnswerKeyText());
            assertNotNull(item.getAnalysis());
        }
    }

    @Test
    @DisplayName("试卷快照：发布后教师改了题库里的答案，这次练习仍按发布时的答案判分；被引用的题不能删")
    void publishedPaperUsesSnapshot() throws Exception {
        Question q = questionService.require(Q_SINGLE, TEACHER_A);
        q.setAnswer("A");
        assertTrue(questionService.save(q, TEACHER_A).isEmpty(), "题库里的题可以照常修改");
        assertEquals("A", one("SELECT answer FROM question WHERE id = ?", Q_SINGLE));

        BizException e = assertThrows(BizException.class, () -> questionService.delete(Q_SINGLE, TEACHER_A));
        assertEquals(400, e.getHttpStatus());
        assertEquals(1, count("SELECT COUNT(*) FROM question WHERE id = ?", Q_SINGLE));

        startAndAnswer(STUDENT_1);
        gradingService.submit(practiceId, STUDENT_1);
        assertEquals("1", one("SELECT is_correct FROM answer_record WHERE question_id = ?", Q_SINGLE),
                "学生答的 B 是发布时的正确答案");
    }
}
