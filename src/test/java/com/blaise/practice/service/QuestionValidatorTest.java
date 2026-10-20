package com.blaise.practice.service;

import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.util.QuestionCodec;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestionValidatorTest {

    private static Question question(QuestionType type, String answer, String... options) {
        Question q = new Question();
        q.setCourseId(1L);
        q.setKpId(2L);
        q.setType(type);
        q.setStem("题干");
        q.setDifficulty(2);
        q.setOptionsJson(QuestionCodec.toOptionsJson(QuestionCodec.buildOptions(List.of(options))));
        q.setAnswer(answer);
        return q;
    }

    @Test
    void validQuestionsOfEveryTypePass() {
        assertTrue(QuestionValidator.validate(question(QuestionType.SINGLE, "B", "甲", "乙", "丙")).isEmpty());
        assertTrue(QuestionValidator.validate(question(QuestionType.MULTIPLE, "A,C", "甲", "乙", "丙")).isEmpty());
        assertTrue(QuestionValidator.validate(question(QuestionType.JUDGE, "F")).isEmpty());
        assertTrue(QuestionValidator.validate(question(QuestionType.BLANK, "[[\"init\"],[\"destroy\"]]")).isEmpty());
        assertTrue(QuestionValidator.validate(question(QuestionType.SHORT, "参考答案")).isEmpty());
    }

    @Test
    void singleChoiceNeedsExactlyOneAnswer() {
        Map<String, String> errors = QuestionValidator.validate(question(QuestionType.SINGLE, "A,B", "甲", "乙"));
        assertEquals("单选题只能有一个正确答案", errors.get("answer"));
    }

    @Test
    void multipleChoiceNeedsAtLeastTwoAnswers() {
        Map<String, String> errors = QuestionValidator.validate(question(QuestionType.MULTIPLE, "A", "甲", "乙"));
        assertTrue(errors.get("answer").startsWith("多选题至少要有两个正确答案"));
    }

    @Test
    void answerMustBeAnExistingOption() {
        Map<String, String> errors = QuestionValidator.validate(question(QuestionType.SINGLE, "D", "甲", "乙"));
        assertEquals("答案 D 不在选项里", errors.get("answer"));
    }

    @Test
    void answerMustBeLetters() {
        Map<String, String> errors = QuestionValidator.validate(question(QuestionType.SINGLE, "1", "甲", "乙"));
        assertTrue(errors.get("answer").startsWith("答案只能填选项字母"));
    }

    @Test
    void choiceNeedsTwoOptionsWithoutGaps() {
        assertTrue(QuestionValidator.validate(question(QuestionType.SINGLE, "A", "甲")).containsKey("options"));
        Map<String, String> gap = QuestionValidator.validate(question(QuestionType.SINGLE, "A", "甲", "", "丙"));
        assertTrue(gap.get("options").startsWith("选项 B 没有填写内容"));
    }

    @Test
    void nonChoiceMustNotHaveOptions() {
        Map<String, String> errors = QuestionValidator.validate(question(QuestionType.JUDGE, "T", "甲", "乙"));
        assertEquals("判断题不需要选项", errors.get("options"));
    }

    @Test
    void judgeAnswerIsTOrF() {
        assertTrue(QuestionValidator.validate(question(QuestionType.JUDGE, "对")).containsKey("answer"));
    }

    @Test
    void blankAndShortNeedAnswers() {
        assertTrue(QuestionValidator.validate(question(QuestionType.BLANK, "[]")).containsKey("answer"));
        assertTrue(QuestionValidator.validate(question(QuestionType.BLANK, "[[]]")).containsKey("answer"));
        assertTrue(QuestionValidator.validate(question(QuestionType.SHORT, "  ")).containsKey("answer"));
    }

    @Test
    void commonFieldsAreChecked() {
        Question q = question(QuestionType.JUDGE, "T");
        q.setStem(" ");
        q.setKpId(null);
        q.setDifficulty(5);
        Map<String, String> errors = QuestionValidator.validate(q);
        assertTrue(errors.keySet().containsAll(List.of("stem", "kpId", "difficulty")));
    }

    @Test
    void missingTypeStopsFurtherChecks() {
        Question q = question(null, null);
        assertEquals("请选择题型", QuestionValidator.validate(q).get("type"));
    }
}
