package com.blaise.practice.service;

import com.blaise.practice.model.KnowledgePoint;
import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionSource;
import com.blaise.practice.model.QuestionStatus;
import com.blaise.practice.model.QuestionType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestionRowParserTest {

    /** 两个一级知识点下各有一个“基础概念”，用来测重名。 */
    private static final KpResolver KPS = new KpResolver(List.of(
            kp(1, null, "Servlet 基础", null),
            kp(2, 1L, "Servlet 生命周期", "Servlet 基础"),
            kp(3, 1L, "基础概念", "Servlet 基础"),
            kp(4, null, "JDBC", null),
            kp(5, 4L, "基础概念", "JDBC")));

    private static KnowledgePoint kp(long id, Long parentId, String name, String parentName) {
        KnowledgePoint kp = new KnowledgePoint();
        kp.setId(id);
        kp.setCourseId(9L);
        kp.setParentId(parentId);
        kp.setName(name);
        kp.setParentName(parentName);
        return kp;
    }

    /** 题型、知识点、难度、题干、选项 A–F、答案、解析。 */
    private static List<String> row(String type, String kp, String difficulty, String stem,
                                    List<String> options, String answer) {
        List<String> cells = new ArrayList<>(List.of(type, kp, difficulty, stem));
        for (int i = 0; i < 6; i++) {
            cells.add(i < options.size() ? options.get(i) : "");
        }
        cells.add(answer);
        cells.add("");
        return cells;
    }

    private static Question parseOk(List<String> cells) {
        List<String> errors = new ArrayList<>();
        Question q = QuestionRowParser.parse(cells, 9L, KPS, errors);
        assertEquals(List.of(), errors);
        return q;
    }

    private static List<String> parseErrors(List<String> cells) {
        List<String> errors = new ArrayList<>();
        QuestionRowParser.parse(cells, 9L, KPS, errors);
        return errors;
    }

    @Test
    void singleChoiceRow() {
        Question q = parseOk(row("单选", "Servlet 生命周期", "1", "init() 何时调用？", List.of("每次请求", "第一次请求"), "b"));
        assertEquals(QuestionType.SINGLE, q.getType());
        assertEquals(2L, q.getKpId());
        assertEquals(1, q.getDifficulty());
        assertEquals("B", q.getAnswer());
        assertEquals(2, q.getOptions().size());
        assertEquals(QuestionStatus.ENABLED, q.getStatus());
        assertEquals(QuestionSource.IMPORT, q.getSource());
    }

    @Test
    void multipleChoiceAnswerWithoutSeparators() {
        Question q = parseOk(row("多选题", "JDBC", "难", "题干", List.of("甲", "乙", "丙"), "CA"));
        assertEquals("A,C", q.getAnswer());
        assertEquals(3, q.getDifficulty());
    }

    @Test
    void judgeBlankAndShortRows() {
        assertEquals("T", parseOk(row("判断", "JDBC", "", "题干", List.of(), "对")).getAnswer());
        assertEquals("[[\"init\",\"init()\"],[\"destroy\"]]",
                parseOk(row("填空", "JDBC", "", "题干", List.of(), "init|init()；destroy")).getAnswer());
        Question shortQ = parseOk(row("简答", "JDBC", "", "题干", List.of(), "参考答案"));
        assertEquals(2, shortQ.getDifficulty(), "难度不填默认为中");
    }

    @Test
    void ambiguousKnowledgePointNeedsParentPath() {
        List<String> errors = parseErrors(row("判断", "基础概念", "", "题干", List.of(), "对"));
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).contains("一级知识点/二级知识点"));
        assertEquals(5L, parseOk(row("判断", "JDBC / 基础概念", "", "题干", List.of(), "对")).getKpId());
    }

    @Test
    void unknownKnowledgePointIsReportedOnce() {
        List<String> errors = parseErrors(row("判断", "不存在", "", "题干", List.of(), "对"));
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).contains("不存在"));
    }

    @Test
    void badJudgeAnswerIsReportedOnce() {
        List<String> errors = parseErrors(row("判断", "JDBC", "", "题干", List.of(), "也许"));
        assertEquals(List.of("判断题答案只能填“对”或“错”"), errors);
    }

    @Test
    void unknownTypeStopsParsing() {
        assertEquals(1, parseErrors(row("论述", "JDBC", "", "题干", List.of(), "")).size());
    }

    @Test
    void nonChoiceWithOptionsIsRejected() {
        List<String> errors = parseErrors(row("简答", "JDBC", "", "题干", List.of("甲"), "参考"));
        assertTrue(errors.contains("简答题不需要填选项"));
    }

    @Test
    void validatorMessagesAreIncluded() {
        List<String> errors = parseErrors(row("单选", "JDBC", "很难", "", List.of("甲", "乙"), "A,B"));
        assertTrue(errors.stream().anyMatch(e -> e.startsWith("难度只能填")));
        assertTrue(errors.contains("请填写题干"));
        assertTrue(errors.contains("单选题只能有一个正确答案"));
    }

    @Test
    void shortRowsAndBlankRows() {
        assertTrue(QuestionRowParser.isBlankRow(Arrays.asList("", " ", null)));
        // 末尾空单元格被 Excel 省略时也能解析
        Question q = parseOk(List.of("简答", "JDBC", "", "题干", "", "", "", "", "", "", "参考"));
        assertEquals("参考", q.getAnswer());
    }
}
