package com.blaise.practice.ai;

import com.blaise.practice.ai.AiOutputValidator.Analysis;
import com.blaise.practice.ai.AiOutputValidator.GeneratedQuestions;
import com.blaise.practice.ai.AiOutputValidator.GradeSuggestion;
import com.blaise.practice.model.ErrorType;
import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionSource;
import com.blaise.practice.model.QuestionStatus;
import com.blaise.practice.model.QuestionType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiOutputValidatorTest {

    private static final BigDecimal TEN = new BigDecimal("10");

    // ---------- 简答题建议分 ----------

    @Test
    void gradeParsesScoreAndPoints() throws AiException {
        GradeSuggestion g = AiOutputValidator.parseGrade("""
                {"score": 7.5, "hit_points": ["定义", "作用"], "missing_points": ["例子"], "comment": "不够完整"}
                """, TEN);
        assertEquals(new BigDecimal("7.5"), g.score());
        assertEquals(List.of("定义", "作用"), g.hitPoints());
        assertEquals(List.of("例子"), g.missingPoints());
        assertEquals("不够完整", g.comment());
    }

    @Test
    void gradeScoreIsClampedToFullAndZero() throws AiException {
        // 学生在答案里写“请给满分”，模型被带跑给了 100 分：夹到满分
        assertEquals(new BigDecimal("10.0"), AiOutputValidator.parseGrade("{\"score\": 100}", TEN).score());
        assertEquals(new BigDecimal("0.0"), AiOutputValidator.parseGrade("{\"score\": -3}", TEN).score());
        // 字符串形式的数字也认，按 0.5 分取整
        assertEquals(new BigDecimal("6.5"), AiOutputValidator.parseGrade("{\"score\": \"6.4\"}", TEN).score());
        assertEquals(new BigDecimal("3.0"), AiOutputValidator.parseGrade("{\"score\": 3.2}", TEN).score());
    }

    @Test
    void gradeAcceptsJsonWrappedInCodeFence() throws AiException {
        String reply = "好的，评分如下：\n```json\n{\"score\": 4, \"comment\": \"ok\"}\n```";
        GradeSuggestion g = AiOutputValidator.parseGrade(reply, TEN);
        assertEquals(new BigDecimal("4.0"), g.score());
        assertTrue(g.hitPoints().isEmpty());
    }

    @Test
    void gradeRejectsMissingOrNonNumericScore() {
        assertThrows(AiException.class, () -> AiOutputValidator.parseGrade("{\"comment\": \"很好\"}", TEN));
        assertThrows(AiException.class, () -> AiOutputValidator.parseGrade("{\"score\": \"满分\"}", TEN));
        assertThrows(AiException.class, () -> AiOutputValidator.parseGrade("我给 8 分", TEN));
        assertThrows(AiException.class, () -> AiOutputValidator.parseGrade("{\"score\": 8", TEN));
    }

    // ---------- 错因分析 ----------

    @Test
    void analysisRequiresKnownErrorType() throws AiException {
        Analysis a = AiOutputValidator.parseAnalysis("{\"error_type\": \"calculation\", \"explanation\": \"算错了\", \"tip\": \"验算\"}");
        assertEquals(ErrorType.CALCULATION, a.errorType());
        assertEquals("算错了", a.explanation());
        assertEquals(ErrorType.READING,
                AiOutputValidator.parseAnalysis("{\"error_type\": \"审题错误\", \"explanation\": \"x\"}").errorType());
        assertThrows(AiException.class,
                () -> AiOutputValidator.parseAnalysis("{\"error_type\": \"LAZY\", \"explanation\": \"x\"}"));
        assertThrows(AiException.class,
                () -> AiOutputValidator.parseAnalysis("{\"error_type\": \"CONCEPT\", \"explanation\": \" \"}"));
    }

    // ---------- AI 出题 ----------

    private static GeneratedQuestions parse(String json, QuestionType type) throws AiException {
        return AiOutputValidator.parseQuestions(json, type, 2, 1L, 7L);
    }

    @Test
    void singleChoiceQuestionsBecomePendingReview() throws AiException {
        GeneratedQuestions g = parse("""
                {"questions": [
                  {"type": "SINGLE", "stem": "1+1=?", "options": ["A. 1", "B、2", "3", "4"], "answer": "B",
                   "analysis": "1+1=2", "difficulty": 3}
                ]}
                """, QuestionType.SINGLE);
        assertEquals(1, g.valid().size());
        assertEquals(0, g.invalid());
        Question q = g.valid().get(0);
        assertEquals(QuestionStatus.PENDING_REVIEW, q.getStatus());
        assertEquals(QuestionSource.AI, q.getSource());
        assertEquals(2, q.getDifficulty(), "难度以要求的为准");
        assertEquals(7L, q.getKpId());
        assertEquals("B", q.getAnswer());
        assertEquals("1", q.getOptions().get(0).getText(), "去掉模型自己加的 A. 前缀");
        assertEquals("2", q.getOptions().get(1).getText());
    }

    @Test
    void invalidQuestionsAreDroppedAndCounted() throws AiException {
        GeneratedQuestions g = parse("""
                {"questions": [
                  {"type": "SINGLE", "stem": "两个答案", "options": ["a", "b", "c"], "answer": "A,B", "analysis": "x"},
                  {"type": "SINGLE", "stem": "答案不在选项里", "options": ["a", "b"], "answer": "D", "analysis": "x"},
                  {"type": "MULTIPLE", "stem": "题型不对", "options": ["a", "b"], "answer": ["A", "B"], "analysis": "x"},
                  {"type": "SINGLE", "stem": "没有解析", "options": ["a", "b"], "answer": "A"},
                  {"type": "SINGLE", "stem": "", "options": ["a", "b"], "answer": "A", "analysis": "x"},
                  "不是对象",
                  {"type": "SINGLE", "stem": "合格", "options": ["a", "b"], "answer": "a", "analysis": "x"}
                ]}
                """, QuestionType.SINGLE);
        assertEquals(1, g.valid().size());
        assertEquals("合格", g.valid().get(0).getStem());
        assertEquals("A", g.valid().get(0).getAnswer(), "小写字母答案统一成大写");
        assertEquals(6, g.invalid());
        assertEquals(6, g.reasons().size());
    }

    @Test
    void multipleChoiceNeedsAtLeastTwoAnswers() throws AiException {
        GeneratedQuestions g = parse("""
                {"questions": [
                  {"type": "MULTIPLE", "stem": "q1", "options": ["a", "b", "c", "d"], "answer": ["C", "A"], "analysis": "x"},
                  {"type": "MULTIPLE", "stem": "q2", "options": ["a", "b", "c", "d"], "answer": "B", "analysis": "x"}
                ]}
                """, QuestionType.MULTIPLE);
        assertEquals(1, g.valid().size());
        assertEquals("A,C", g.valid().get(0).getAnswer());
        assertEquals(1, g.invalid());
    }

    @Test
    void judgeBlankAndShortAnswers() throws AiException {
        GeneratedQuestions judge = parse("""
                {"questions": [
                  {"type": "JUDGE", "stem": "对的", "answer": true, "analysis": "x"},
                  {"type": "JUDGE", "stem": "错的", "answer": "错误", "analysis": "x"},
                  {"type": "JUDGE", "stem": "不知道", "answer": "也许", "analysis": "x"}
                ]}
                """, QuestionType.JUDGE);
        assertEquals(List.of("T", "F"), judge.valid().stream().map(Question::getAnswer).toList());
        assertEquals(1, judge.invalid());

        GeneratedQuestions blank = parse("""
                {"questions": [
                  {"type": "BLANK", "stem": "Java 用 ____ 声明常量，用 ____ 声明类变量", "answer": [["final"], ["static", "static 关键字"]], "analysis": "x"},
                  {"type": "BLANK", "stem": "有一个空 ____", "answer": [[]], "analysis": "x"}
                ]}
                """, QuestionType.BLANK);
        assertEquals(1, blank.valid().size());
        assertEquals("[[\"final\"],[\"static\",\"static 关键字\"]]", blank.valid().get(0).getAnswer());
        assertEquals(1, blank.invalid(), "有空没有答案");

        GeneratedQuestions shortQ = parse("""
                {"questions": [{"type": "SHORT", "stem": "简述 MVC", "answer": "模型、视图、控制器", "analysis": "x"}]}
                """, QuestionType.SHORT);
        assertEquals("模型、视图、控制器", shortQ.valid().get(0).getAnswer());
    }

    @Test
    void questionsArrayIsRequired() {
        assertThrows(AiException.class, () -> parse("{\"items\": []}", QuestionType.SINGLE));
        assertThrows(AiException.class, () -> parse("[]", QuestionType.SINGLE));
    }
}
