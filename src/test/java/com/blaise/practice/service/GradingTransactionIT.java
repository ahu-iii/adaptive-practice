package com.blaise.practice.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 判分事务（spec §4）：整体成功或整体回滚；交卷后不能再改答案；到点自动交卷。 */
class GradingTransactionIT extends DbIntegration {

    @Test
    @DisplayName("交卷判分：多选少选得一半，做错的题进错题本，状态变为已出分")
    void submitGradesAndRecordsWrongItems() throws Exception {
        startAndAnswer(STUDENT_1);

        gradingService.submit(practiceId, STUDENT_1);

        assertEquals("GRADED", submissionStatus(STUDENT_1));
        assertEquals(0, expectedScore().compareTo(new BigDecimal(
                one("SELECT total_score FROM submission WHERE practice_id = ? AND student_id = ?", practiceId, STUDENT_1))));
        assertEquals("1", one("SELECT is_correct FROM answer_record WHERE question_id = ?", Q_SINGLE));
        assertEquals("0", one("SELECT is_correct FROM answer_record WHERE question_id = ?", Q_MULTI));
        assertEquals(0, paperScore(Q_MULTI).divide(BigDecimal.valueOf(2)).compareTo(
                new BigDecimal(one("SELECT score FROM answer_record WHERE question_id = ?", Q_MULTI))));
        assertEquals(2, count("SELECT COUNT(*) FROM wrong_item WHERE student_id = ? AND question_id IN (?, ?)",
                STUDENT_1, Q_MULTI, Q_JUDGE));
        assertEquals(0, count("SELECT COUNT(*) FROM wrong_item WHERE question_id = ?", Q_SINGLE), "做对的题不进错题本");
    }

    @Test
    @DisplayName("判分中途出错（写错题本失败）：整个事务回滚，答卷回到作答中，修好后可以再交")
    void failureInTheMiddleRollsEverythingBack() throws Exception {
        startAndAnswer(STUDENT_1);
        // 判分的顺序是：改状态 → 写每题得分 → 写错题本 → 回写总分。让第三步失败，前两步应该一起撤销
        exec("""
                CREATE TRIGGER it_fail_wrong_item BEFORE INSERT ON wrong_item FOR EACH ROW
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'integration test: wrong_item insert fails'""");
        try {
            RuntimeException e = assertThrows(RuntimeException.class, () -> gradingService.submit(practiceId, STUDENT_1));
            assertFalse(e instanceof BizException, "这是系统错误（500），不是“已经交过了”这类业务提示");

            assertEquals("IN_PROGRESS", submissionStatus(STUDENT_1), "第一步改的状态被回滚");
            assertNull(one("SELECT submitted_at FROM submission WHERE practice_id = ? AND student_id = ?",
                    practiceId, STUDENT_1));
            assertEquals(0, count("SELECT COUNT(*) FROM answer_record WHERE score IS NOT NULL OR is_correct IS NOT NULL"),
                    "第二步写的得分被回滚");
            assertEquals(0, count("SELECT COUNT(*) FROM wrong_item"));
            assertEquals(3, count("SELECT COUNT(*) FROM answer_record WHERE answer IS NOT NULL"), "学生保存的答案还在");
        } finally {
            exec("DROP TRIGGER IF EXISTS it_fail_wrong_item");
        }

        gradingService.submit(practiceId, STUDENT_1);
        assertEquals("GRADED", submissionStatus(STUDENT_1));
    }

    @Test
    @DisplayName("交卷后自动保存被拒绝（409），已判分的答案不会被改掉")
    void savingAfterSubmitIsRejected() throws Exception {
        startAndAnswer(STUDENT_1);
        gradingService.submit(practiceId, STUDENT_1);

        BizException e = assertThrows(BizException.class,
                () -> answerService.save(practiceId, STUDENT_1, Map.of(Q_JUDGE, List.of("T"))));

        assertEquals(409, e.getHttpStatus());
        assertEquals("F", one("SELECT answer FROM answer_record WHERE question_id = ?", Q_JUDGE));
    }

    @Test
    @DisplayName("到截止时间：定时任务把没交的答卷自动交卷判分，练习变为已出分；再跑一轮不重复判分")
    void deadlineJobAutoSubmitsAndScores() throws Exception {
        startAndAnswer(STUDENT_1);
        gradingService.submit(practiceId, STUDENT_1);
        // 学生 2 开始了但只答了一道，没交卷
        answerService.start(practiceId, STUDENT_2);
        answerService.save(practiceId, STUDENT_2, Map.of(Q_SINGLE, List.of("B")));
        passDeadline();

        DeadlineJob job = new DeadlineJob();
        job.runOnce(LocalDateTime.now());

        assertEquals("GRADED", submissionStatus(STUDENT_2));
        assertEquals("1", one("SELECT auto_submitted FROM submission WHERE student_id = ?", STUDENT_2));
        assertEquals("0", one("SELECT auto_submitted FROM submission WHERE student_id = ?", STUDENT_1), "手动交的不受影响");
        assertEquals(0, paperScore(Q_SINGLE).compareTo(
                new BigDecimal(one("SELECT total_score FROM submission WHERE student_id = ?", STUDENT_2))));
        assertEquals(2, count("SELECT COUNT(*) FROM wrong_item WHERE student_id = ?", STUDENT_2), "没作答的两道题算错，进错题本");
        assertEquals("SCORED", one("SELECT status FROM practice WHERE id = ?", practiceId), "只有客观题，这一轮直接出分");

        job.runOnce(LocalDateTime.now());
        assertEquals(1, count("SELECT MAX(wrong_count) FROM wrong_item WHERE student_id = ?", STUDENT_2));
    }
}
