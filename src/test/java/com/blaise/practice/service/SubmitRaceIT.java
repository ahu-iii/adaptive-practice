package com.blaise.practice.service;

import com.blaise.practice.dao.SubmissionDao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 并发：重复开始、同时交卷、手动交卷和自动交卷撞车（spec §3.3）。 */
class SubmitRaceIT extends DbIntegration {

    private static final int THREADS = 8;

    @Test
    @DisplayName("8 个线程同时点“开始作答”，只生成一条作答记录")
    void startingTwiceCreatesOneSubmission() throws Exception {
        List<Callable<Void>> tasks = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            tasks.add(() -> {
                answerService.start(practiceId, STUDENT_1);
                return null;
            });
        }
        List<Outcome<Void>> outcomes = race(tasks);

        assertTrue(outcomes.stream().allMatch(Outcome::ok), "重复点开始不报错，直接进作答页");
        assertEquals(1, count("SELECT COUNT(*) FROM submission WHERE practice_id = ? AND student_id = ?",
                practiceId, STUDENT_1));
    }

    @Test
    @DisplayName("8 个线程同时交卷：只成功一次，其余都是 409，分数和错题只记一次")
    void concurrentSubmitSucceedsExactlyOnce() throws Exception {
        startAndAnswer(STUDENT_1);

        List<Callable<Void>> tasks = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            tasks.add(() -> {
                gradingService.submit(practiceId, STUDENT_1);
                return null;
            });
        }
        List<Outcome<Void>> outcomes = race(tasks);

        assertEquals(1, outcomes.stream().filter(Outcome::ok).count(), "只有一次交卷成功");
        assertEquals(THREADS - 1, outcomes.stream().filter(Outcome::conflict).count(), "其余都是 409“已经交过了”");
        assertGradedOnce(false);
    }

    @Test
    @DisplayName("学生手动交卷和定时任务自动交卷撞车：只有一方成功，只判一次分")
    void manualSubmitRacesWithAutoSubmit() throws Exception {
        startAndAnswer(STUDENT_1);
        long submissionId = count("SELECT id FROM submission WHERE practice_id = ? AND student_id = ?",
                practiceId, STUDENT_1);
        SubmissionDao.Overdue overdue = new SubmissionDao.Overdue(submissionId, practiceId, STUDENT_1, COURSE_A);

        List<Outcome<Boolean>> outcomes = race(List.of(
                () -> {
                    gradingService.submit(practiceId, STUDENT_1);
                    return true;
                },
                () -> gradingService.autoSubmit(overdue, LocalDateTime.now())));

        Outcome<Boolean> manual = outcomes.get(0);
        Outcome<Boolean> auto = outcomes.get(1);
        assertTrue(auto.ok(), "自动交卷发现已经交过时返回 false，不抛异常（定时任务不能被一条记录打断）");
        boolean manualWon = manual.ok();
        boolean autoWon = Boolean.TRUE.equals(auto.value());
        assertTrue(manualWon ^ autoWon, "有且只有一方交卷成功");
        if (!manualWon) {
            assertTrue(manual.conflict(), "输的一方是手动交卷时，学生收到 409");
        }
        assertGradedOnce(autoWon);
    }

    /** 答卷已出分、分数正确、做错的两道题各进错题本一次（wrong_count 是 1 而不是 2）。 */
    private void assertGradedOnce(boolean auto) throws Exception {
        assertEquals("GRADED", submissionStatus(STUDENT_1));
        assertEquals(auto ? "1" : "0", one("SELECT auto_submitted FROM submission WHERE practice_id = ? AND student_id = ?",
                practiceId, STUDENT_1));
        assertEquals(0, expectedScore().compareTo(new java.math.BigDecimal(
                one("SELECT total_score FROM submission WHERE practice_id = ? AND student_id = ?", practiceId, STUDENT_1))));
        assertEquals(2, count("SELECT COUNT(*) FROM wrong_item WHERE student_id = ?", STUDENT_1), "多选少选、判断错，共两道");
        assertEquals(1, count("SELECT MAX(wrong_count) FROM wrong_item WHERE student_id = ?", STUDENT_1),
                "判了两次分的话这里会是 2");
    }
}
