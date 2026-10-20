package com.blaise.practice.util;

import com.blaise.practice.model.QuestionOption;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestionCodecTest {

    @Test
    void choiceAnswerIsUppercasedSortedAndDeduplicated() {
        assertEquals("A,C", QuestionCodec.normalizeChoiceAnswer("c, a"));
        assertEquals("A,C,D", QuestionCodec.normalizeChoiceAnswer("ACD"));
        assertEquals("A,B", QuestionCodec.normalizeChoiceAnswer("B、A，A"));
        assertEquals("B", QuestionCodec.normalizeChoiceAnswer(" b "));
        assertEquals("", QuestionCodec.normalizeChoiceAnswer("  "));
    }

    @Test
    void nonLetterTokensAreKeptForValidatorToReject() {
        assertTrue(QuestionCodec.normalizeChoiceAnswer("A,1").contains("1"));
    }

    @Test
    void judgeAcceptsCommonSpellings() {
        for (String s : List.of("对", "正确", "T", "true", "√")) {
            assertEquals("T", QuestionCodec.parseJudge(s), s);
        }
        for (String s : List.of("错", "错误", "F", "False", "×")) {
            assertEquals("F", QuestionCodec.parseJudge(s), s);
        }
        assertNull(QuestionCodec.parseJudge("也许"));
        assertNull(QuestionCodec.parseJudge(null));
    }

    @Test
    void blankLinesRoundTrip() {
        String json = QuestionCodec.blankLinesToJson("destroy | destroy()\n\n  init  \r\n");
        assertEquals("[[\"destroy\",\"destroy()\"],[\"init\"]]", json);
        assertEquals("destroy | destroy()\ninit", QuestionCodec.toBlankLines(json));
    }

    @Test
    void excelBlankSeparatorAcceptsFullWidthPunctuation() {
        List<List<String>> blanks = QuestionCodec.splitBlanks("init｜init()；destroy;", "[;；]");
        assertEquals(List.of(List.of("init", "init()"), List.of("destroy")), blanks);
    }

    @Test
    void duplicateAlternativesAreDropped() {
        assertEquals(List.of(List.of("a")), QuestionCodec.splitBlanks("a|a| a", "\\R"));
    }

    @Test
    void buildOptionsDropsTrailingEmptyRowsButKeepsGaps() {
        List<QuestionOption> options = QuestionCodec.buildOptions(Arrays.asList("甲", "", "丙", " ", null, ""));
        assertEquals(3, options.size());
        assertEquals("A", options.get(0).getKey());
        assertEquals("", options.get(1).getText());
        assertEquals("C", options.get(2).getKey());
    }

    @Test
    void optionsJsonRoundTrip() {
        List<QuestionOption> options = QuestionCodec.buildOptions(List.of("甲", "乙"));
        String json = QuestionCodec.toOptionsJson(options);
        List<QuestionOption> parsed = QuestionCodec.parseOptions(json);
        assertEquals("乙", parsed.get(1).getText());
        assertNull(QuestionCodec.toOptionsJson(List.of()));
    }

    @Test
    void brokenJsonParsesAsEmpty() {
        assertTrue(QuestionCodec.parseOptions("{not json").isEmpty());
        assertTrue(QuestionCodec.parseBlanks("[[").isEmpty());
        assertTrue(QuestionCodec.parseBlanks(null).isEmpty());
    }
}
