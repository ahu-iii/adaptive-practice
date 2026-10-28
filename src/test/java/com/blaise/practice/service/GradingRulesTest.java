package com.blaise.practice.service;

import com.blaise.practice.model.QuestionType;
import com.blaise.practice.service.GradingRules.Mark;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GradingRulesTest {

    private static Mark grade(QuestionType type, String standard, String answer, String full) {
        return GradingRules.grade(type, standard, answer, new BigDecimal(full));
    }

    private static void assertMark(boolean correct, String score, Mark mark) {
        assertEquals(correct, mark.correct(), "是否答对");
        assertEquals(new BigDecimal(score), mark.score(), "得分");
    }

    @Test
    void singleAndJudgeMustMatchExactly() {
        assertMark(true, "2.0", grade(QuestionType.SINGLE, "B", "B", "2"));
        assertMark(false, "0.0", grade(QuestionType.SINGLE, "B", "C", "2"));
        assertMark(false, "0.0", grade(QuestionType.SINGLE, "B", null, "2"));
        assertMark(true, "1.0", grade(QuestionType.JUDGE, "T", "T", "1"));
        assertMark(false, "0.0", grade(QuestionType.JUDGE, "T", "F", "1"));
    }

    @Test
    void multipleGivesFullHalfOrZero() {
        assertMark(true, "5.0", grade(QuestionType.MULTIPLE, "A,C,D", "A,C,D", "5"));
        assertMark(false, "2.5", grade(QuestionType.MULTIPLE, "A,C,D", "A,D", "5"), "少选得一半");
        assertMark(false, "0.0", grade(QuestionType.MULTIPLE, "A,C,D", "A,B", "5"), "有错选得 0 分");
        assertMark(false, "0.0", grade(QuestionType.MULTIPLE, "A,C,D", "A,B,C,D", "5"), "多选也是错选");
        assertMark(false, "0.0", grade(QuestionType.MULTIPLE, "A,C,D", null, "5"));
    }

    @Test
    void halfScoreIsFlooredToHalfPoints() {
        assertMark(false, "1.0", grade(QuestionType.MULTIPLE, "A,B", "A", "2.5"), "1.25 向下取到 1");
        assertMark(false, "0.5", grade(QuestionType.MULTIPLE, "A,B", "B", "1"));
        assertMark(false, "0.0", grade(QuestionType.MULTIPLE, "A,B", "B", "0.5"), "0.25 不到半分");
    }

    @Test
    void blanksAreScoredPerBlankAndAcceptAlternatives() {
        String std = "[[\"init\"],[\"destroy\",\"destroy()\"]]";
        assertMark(true, "3.0", grade(QuestionType.BLANK, std, "[\"init\",\"destroy()\"]", "3"));
        assertMark(false, "1.5", grade(QuestionType.BLANK, std, "[\"init\",\"service\"]", "3"), "对一空得一半");
        assertMark(false, "1.5", grade(QuestionType.BLANK, std, "[\"\",\"destroy\"]", "3"));
        assertMark(false, "0.0", grade(QuestionType.BLANK, std, null, "3"));
    }

    @Test
    void blankShareIsFlooredWhenNotDivisible() {
        String std = "[[\"a\"],[\"b\"],[\"c\"]]";
        assertMark(false, "0.5", grade(QuestionType.BLANK, std, "[\"a\",\"x\",\"x\"]", "2"), "2/3 分向下取到 0.5");
        assertMark(false, "1.0", grade(QuestionType.BLANK, std, "[\"a\",\"b\",\"x\"]", "2"), "4/3 分向下取到 1");
        assertMark(true, "2.0", grade(QuestionType.BLANK, std, "[\"a\",\"b\",\"c\"]", "2"), "全对给满分，不受取整影响");
    }

    @Test
    void blanksIgnoreWidthCaseAndSurroundingSpaces() {
        String std = "[[\"continue\"]]";
        assertMark(true, "2.0", grade(QuestionType.BLANK, std, "[\"ｃｏｎｔｉｎｕｅ\"]", "2"), "全角字母");
        assertMark(true, "2.0", grade(QuestionType.BLANK, std, "[\"　Continue \"]", "2"), "全角空格和大小写");
        assertMark(false, "0.0", grade(QuestionType.BLANK, std, "[\"cont inue\"]", "2"), "中间的空格不忽略");
        assertEquals("f(x)=1", GradingRules.normalizeBlank("Ｆ（ｘ）＝１"));
        assertEquals("", GradingRules.normalizeBlank(null));
    }

    @Test
    void shortAnswerIsNotAutoGraded() {
        assertNull(grade(QuestionType.SHORT, "参考答案", "我的回答", "10"));
    }

    @Test
    void unansweredShortAnswerIsZeroWithoutReview() {
        assertMark(false, "0.0", grade(QuestionType.SHORT, "参考答案", null, "10"));
        assertMark(false, "0.0", grade(QuestionType.SHORT, "参考答案", "   ", "10"));
    }

    @Test
    void floorToHalf() {
        assertEquals(new BigDecimal("1.0"), GradingRules.floorToHalf(new BigDecimal("1.25")));
        assertEquals(new BigDecimal("2.5"), GradingRules.floorToHalf(new BigDecimal("2.5")));
        assertEquals(new BigDecimal("0.0"), GradingRules.floorToHalf(new BigDecimal("0.3")));
    }

    private static void assertMark(boolean correct, String score, Mark mark, String message) {
        assertEquals(correct, mark.correct(), message);
        assertEquals(new BigDecimal(score), mark.score(), message);
    }
}
