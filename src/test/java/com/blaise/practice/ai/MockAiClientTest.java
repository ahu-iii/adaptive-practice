package com.blaise.practice.ai;

import com.blaise.practice.model.QuestionType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 模拟模型的输出必须能通过真实的校验器，否则 AI_MOCK=true 时演示流程会断。 */
class MockAiClientTest {

    private final MockAiClient client = new MockAiClient();

    @Test
    void generatedQuestionsOfEveryTypePassValidation() throws AiException {
        for (QuestionType type : QuestionType.values()) {
            Prompt p = PromptLoader.load(AiFeature.GEN_QUESTION.getPrompt(), Map.of("course", "Java", "kp", "集合",
                    "type", type.getLabel(), "type_code", type.name(), "difficulty", "中", "difficulty_code", "2",
                    "count", "2", "format", "-"));
            var g = AiOutputValidator.parseQuestions(client.chat(p).content(), type, 2, 1L, 1L);
            assertEquals(2, g.valid().size(), type + " " + g.reasons());
        }
    }

    @Test
    void gradeAndAnalysisPassValidation() throws AiException {
        Prompt grade = PromptLoader.load(AiFeature.GRADE_SHORT.getPrompt(),
                Map.of("stem", "s", "reference", "0123456789", "full", "10", "answer", "01234"));
        assertEquals(new BigDecimal("5.0"), AiOutputValidator.parseGrade(client.chat(grade).content(), BigDecimal.TEN).score());

        Prompt analyze = PromptLoader.load(AiFeature.ANALYZE_WRONG.getPrompt(), Map.of("type", "单选题", "stem", "s",
                "options", "无", "standard", "A", "analysis", "无", "answer", "B"));
        assertTrue(AiOutputValidator.parseAnalysis(client.chat(analyze).content()).explanation().contains("模拟"));
    }
}
