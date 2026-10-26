package com.blaise.practice.model;

import com.blaise.practice.util.JsonUtil;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperQuestionTest {

    static PaperQuestion paperOf(QuestionType type, String optionsJson, String answer, int seq) {
        Question q = new Question();
        q.setId(100L + seq);
        q.setKpId(1L);
        q.setType(type);
        q.setStem("题干 " + seq);
        q.setOptionsJson(optionsJson);
        q.setAnswer(answer);
        q.setAnalysis("这是解析，截止前不能给学生看");
        q.setDifficulty(2);
        PracticeQuestion pq = new PracticeQuestion();
        pq.setSeq(seq);
        pq.setQuestionId(q.getId());
        pq.setScore(new BigDecimal("5.0"));
        pq.setContent(QuestionSnapshot.fromJson(QuestionSnapshot.of(q, pq.getScore()).toJson()));
        return PaperQuestion.of(pq);
    }

    static final String ABCD = "[{\"key\":\"A\",\"text\":\"甲\"},{\"key\":\"B\",\"text\":\"乙\"},{\"key\":\"C\",\"text\":\"丙\"},{\"key\":\"D\",\"text\":\"丁\"}]";

    @Test
    void studentViewCarriesNoAnswerOrAnalysis() {
        PaperQuestion q = paperOf(QuestionType.MULTIPLE, ABCD, "A,C", 2);

        String json = JsonUtil.toJson(q);
        assertFalse(json.contains("A,C"), json);
        assertFalse(json.contains("解析"), json);
        assertEquals(4, q.getOptions().size());
        assertEquals("5", q.getScoreText());
        assertFalse(q.isAnswered());
    }

    @Test
    void blankCountComesFromTheNumberOfStandardAnswers() {
        PaperQuestion q = paperOf(QuestionType.BLANK, null, "[[\"init\",\"init()\"],[\"destroy\"]]", 3);

        assertEquals(2, q.getBlankCount());
        assertEquals(List.of("", ""), q.getBlankAnswers());
        assertFalse(JsonUtil.toJson(q).contains("destroy"));
    }

    @Test
    void savedAnswersAreEchoedBack() {
        PaperQuestion multiple = paperOf(QuestionType.MULTIPLE, ABCD, "A,C", 1);
        multiple.setAnswer("B,D");
        assertEquals(Set.of("B", "D"), multiple.getChosenKeys());
        assertTrue(multiple.isAnswered());

        PaperQuestion blank = paperOf(QuestionType.BLANK, null, "[[\"a\"],[\"b\"],[\"c\"]]", 2);
        blank.setAnswer("[\"x\",\"\"]");
        assertEquals(List.of("x", "", ""), blank.getBlankAnswers());

        PaperQuestion judge = paperOf(QuestionType.JUDGE, null, "T", 3);
        judge.setAnswer("F");
        assertEquals(Set.of("F"), judge.getChosenKeys());
    }

    @Test
    void judgeAndShortHaveNoOptions() {
        assertTrue(paperOf(QuestionType.JUDGE, null, "T", 1).getOptions().isEmpty());
        assertEquals(0, paperOf(QuestionType.SHORT, null, "要点", 2).getBlankCount());
    }
}
