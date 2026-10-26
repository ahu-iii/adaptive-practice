package com.blaise.practice.service;

import com.blaise.practice.model.PaperQuestion;
import com.blaise.practice.model.PracticeQuestion;
import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionSnapshot;
import com.blaise.practice.model.QuestionType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnswerRulesTest {

    private static final String ABCD = "[{\"key\":\"A\",\"text\":\"甲\"},{\"key\":\"B\",\"text\":\"乙\"},{\"key\":\"C\",\"text\":\"丙\"},{\"key\":\"D\",\"text\":\"丁\"}]";

    private static PaperQuestion paper(QuestionType type, String optionsJson, String answer) {
        Question q = new Question();
        q.setId(7L);
        q.setType(type);
        q.setStem("题干");
        q.setOptionsJson(optionsJson);
        q.setAnswer(answer);
        PracticeQuestion pq = new PracticeQuestion();
        pq.setSeq(3);
        pq.setQuestionId(7L);
        pq.setScore(new BigDecimal("4.0"));
        pq.setContent(QuestionSnapshot.of(q, pq.getScore()));
        return PaperQuestion.of(pq);
    }

    private static String normalize(PaperQuestion q, String... values) {
        return AnswerRules.normalize(q, Arrays.asList(values));
    }

    @Test
    void singleChoiceKeepsOneKnownOption() {
        PaperQuestion q = paper(QuestionType.SINGLE, ABCD, "B");
        assertEquals("C", normalize(q, " c "));
        assertNull(normalize(q));
        assertNull(normalize(q, ""));
        assertThrows(BizException.class, () -> normalize(q, "E"));
        assertThrows(BizException.class, () -> normalize(q, "A", "B"));
    }

    @Test
    void multipleChoiceIsSortedAndDeduplicatedLikeTheStandardAnswer() {
        PaperQuestion q = paper(QuestionType.MULTIPLE, ABCD, "A,C");
        assertEquals("A,C,D", normalize(q, "D", "a", "C", "A"));
        assertEquals("B", normalize(q, "B"));
        assertNull(normalize(q));
        assertThrows(BizException.class, () -> normalize(q, "A", "Z"));
    }

    @Test
    void judgeIsStoredAsTOrF() {
        PaperQuestion q = paper(QuestionType.JUDGE, null, "T");
        assertEquals("T", normalize(q, "T"));
        assertEquals("F", normalize(q, "f"));
        assertNull(normalize(q, " "));
        assertThrows(BizException.class, () -> normalize(q, "maybe"));
    }

    @Test
    void blanksBecomeAJsonArrayWithOneItemPerBlank() {
        PaperQuestion q = paper(QuestionType.BLANK, null, "[[\"init\"],[\"destroy\",\"destroy()\"]]");
        assertEquals("[\"init\",\"\"]", normalize(q, " init ", ""));
        assertEquals("[\"含\\\"引号\\\"\",\"b\"]", normalize(q, "含\"引号\"", "b"));
        assertNull(normalize(q, " ", ""), "每个空都没填就是未作答");
        assertThrows(BizException.class, () -> normalize(q, "only one"));
        assertThrows(BizException.class, () -> normalize(q, "x".repeat(AnswerRules.MAX_BLANK_LENGTH + 1), ""));
    }

    @Test
    void shortAnswerKeepsInnerLineBreaksButTrimsTheEnds() {
        PaperQuestion q = paper(QuestionType.SHORT, null, "要点");
        assertEquals("第一点\n  第二点", normalize(q, "\n第一点\n  第二点\n\n"));
        assertNull(normalize(q, "   \n"));
        BizException tooLong = assertThrows(BizException.class, () -> normalize(q, "字".repeat(AnswerRules.MAX_SHORT_LENGTH + 1)));
        assertTrue(tooLong.getMessage().contains("第 3 题"));
    }

    @Test
    void nullValuesMeanCleared() {
        assertNull(AnswerRules.normalize(paper(QuestionType.SINGLE, ABCD, "A"), null));
        assertNull(AnswerRules.normalize(paper(QuestionType.MULTIPLE, ABCD, "A,B"), List.of()));
    }
}
