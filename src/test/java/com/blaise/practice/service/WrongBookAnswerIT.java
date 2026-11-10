package com.blaise.practice.service;

import com.blaise.practice.dao.WrongItemDao;
import com.blaise.practice.model.WrongItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 错题本显示“我当时的答案”：取练习、今日复习、专项练习里最近一次答错的那次，只看自己的。 */
class WrongBookAnswerIT extends DbIntegration {

    private final WrongBookService wrongBook = new WrongBookService();
    private final WrongItemDao dao = new WrongItemDao();

    private Map<Long, WrongItem> wrongBookOf(long studentId) throws Exception {
        return wrongBook.list(studentId, null, null, null, null, 1).getItems().stream()
                .collect(Collectors.toMap(WrongItem::getQuestionId, Function.identity()));
    }

    @Test
    @DisplayName("交卷后错题本带出当时的答案；练习没截止时只标选择、不给正确选项；没作答的显示为空")
    void showsAnswerFromPractice() throws Exception {
        startAndAnswer(STUDENT_1);
        gradingService.submit(practiceId, STUDENT_1);
        answerService.start(practiceId, STUDENT_2);
        gradingService.submit(practiceId, STUDENT_2);

        Map<Long, WrongItem> mine = wrongBookOf(STUDENT_1);
        WrongItem multi = mine.get(Q_MULTI);
        assertNotNull(multi.getLastAnswer());
        assertEquals(Set.of("A"), multi.getLastAnswer().getChosenKeys());
        assertTrue(multi.getLastAnswer().getWhenText().endsWith("练习《第一次练习》"), multi.getLastAnswer().getWhenText());
        assertTrue(multi.isLocked());
        assertEquals(Set.of(), multi.getKeyKeys(), "练习没截止，不能借选项上的勾带出正确答案");
        assertEquals("错", mine.get(Q_JUDGE).getLastAnswer().getText());

        WrongItem blank = wrongBookOf(STUDENT_2).get(Q_SINGLE);
        assertTrue(blank.getLastAnswer().isBlank(), "学生 2 什么都没答");

        passDeadline();
        assertEquals(Set.of("A", "C"), wrongBookOf(STUDENT_1).get(Q_MULTI).getKeyKeys(), "截止后选项上画出正确答案");
    }

    @Test
    @DisplayName("复习或专项练习里更晚答错，显示更晚的那次；答对的记录和别人的记录不算")
    void latestWrongAcrossSources() throws Exception {
        startAndAnswer(STUDENT_1);
        gradingService.submit(practiceId, STUDENT_1);
        long wrongId = Long.parseLong(one("SELECT id FROM wrong_item WHERE student_id = ? AND question_id = ?",
                STUDENT_1, Q_MULTI));
        LocalDateTime now = LocalDateTime.now().withNano(0);
        exec("INSERT INTO review_log (wrong_item_id, answer, is_correct, created_at) VALUES (?, 'B', 0, ?)",
                wrongId, now.plusMinutes(1));
        exec("""
                INSERT INTO drill_record (student_id, course_id, kp_id, question_id, answer, is_correct, created_at)
                VALUES (?, 1, 1, ?, 'B,C', 0, ?), (?, 1, 1, ?, 'A,C', 1, ?), (?, 1, 1, ?, 'C', 0, ?)""",
                STUDENT_1, Q_MULTI, now.plusMinutes(2),
                STUDENT_1, Q_MULTI, now.plusMinutes(3),
                STUDENT_2, Q_MULTI, now.plusMinutes(4));

        WrongItemDao.LastWrong last = dao.findLatestWrongAnswers(STUDENT_1, List.of(Q_MULTI, Q_JUDGE)).get(Q_MULTI);
        assertEquals("B,C", last.answer(), "答对的那次（A,C）和学生 2 的（C）不算");
        assertEquals("DRILL", last.source());
        assertEquals("专项练习", wrongBookOf(STUDENT_1).get(Q_MULTI).getLastAnswer().getWhenText().substring(8));
        assertEquals("B,C", dao.findLatestWrongAnswer(STUDENT_1, Q_MULTI), "AI 错因分析用的也是这一次");

        assertNull(dao.findLatestWrongAnswers(STUDENT_2, List.of(Q_JUDGE)).get(Q_JUDGE), "学生 2 没做错过这道题");
    }
}
