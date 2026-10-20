package com.blaise.practice.service;

import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionOption;
import com.blaise.practice.model.QuestionSource;
import com.blaise.practice.model.QuestionStatus;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.util.QuestionCodec;

import java.util.ArrayList;
import java.util.List;

/**
 * Excel 导入模板的一行 → 题目（纯规则，不依赖 POI，便于单元测试）。
 * 列顺序见 {@link #HEADERS}；读单元格、处理文件格式在 QuestionImportService 里。
 */
public final class QuestionRowParser {

    public static final List<String> HEADERS = List.of(
            "题型", "知识点", "难度", "题干",
            "选项A", "选项B", "选项C", "选项D", "选项E", "选项F",
            "答案", "解析");

    private static final int COL_TYPE = 0;
    private static final int COL_KP = 1;
    private static final int COL_DIFFICULTY = 2;
    private static final int COL_STEM = 3;
    private static final int COL_OPTION_FIRST = 4;
    private static final int COL_ANSWER = 10;
    private static final int COL_ANALYSIS = 11;

    /** Excel 里多个空之间用分号分隔（半角、全角都认）。 */
    public static final String BLANK_SEPARATOR = "[;；]";

    private QuestionRowParser() {
    }

    /**
     * 解析一行。错误追加到 errors；有错误时返回值不可用。
     *
     * @param cells 已转成字符串的单元格，可以比 HEADERS 短（末尾空单元格）
     */
    public static Question parse(List<String> cells, long courseId, KpResolver kps, List<String> errors) {
        Question q = new Question();
        q.setCourseId(courseId);
        q.setStatus(QuestionStatus.ENABLED);
        q.setSource(QuestionSource.IMPORT);

        QuestionType type = QuestionType.parse(cell(cells, COL_TYPE));
        if (type == null) {
            errors.add("题型只能是单选、多选、判断、填空、简答");
            return q;
        }
        q.setType(type);

        try {
            q.setKpId(kps.resolve(cell(cells, COL_KP)));
        } catch (IllegalArgumentException e) {
            errors.add(e.getMessage());
        }

        Integer difficulty = parseDifficulty(cell(cells, COL_DIFFICULTY));
        if (difficulty == null) {
            errors.add("难度只能填 1、2、3 或 易、中、难（不填默认为中）");
        } else {
            q.setDifficulty(difficulty);
        }

        q.setStem(cell(cells, COL_STEM));
        q.setAnalysis(emptyToNull(cell(cells, COL_ANALYSIS)));

        if (type.isChoice()) {
            List<String> texts = new ArrayList<>();
            for (int i = 0; i < QuestionCodec.MAX_OPTIONS; i++) {
                texts.add(cell(cells, COL_OPTION_FIRST + i));
            }
            List<QuestionOption> options = QuestionCodec.buildOptions(texts);
            q.setOptionsJson(QuestionCodec.toOptionsJson(options));
        } else {
            for (int i = 0; i < QuestionCodec.MAX_OPTIONS; i++) {
                if (!cell(cells, COL_OPTION_FIRST + i).isEmpty()) {
                    errors.add(type.getLabel() + "题不需要填选项");
                    break;
                }
            }
        }

        String rawAnswer = cell(cells, COL_ANSWER);
        switch (type) {
            case SINGLE, MULTIPLE -> q.setAnswer(QuestionCodec.normalizeChoiceAnswer(rawAnswer));
            case JUDGE -> {
                String judge = QuestionCodec.parseJudge(rawAnswer);
                if (judge == null) {
                    errors.add("判断题答案只能填“对”或“错”");
                }
                q.setAnswer(judge);
            }
            case BLANK -> q.setAnswer(QuestionCodec.toBlanksJson(
                    QuestionCodec.splitBlanks(rawAnswer, BLANK_SEPARATOR)));
            case SHORT -> q.setAnswer(rawAnswer);
        }

        // 已经单独报过的字段，校验器的同类提示不再重复
        QuestionValidator.validate(q).forEach((field, msg) -> {
            boolean reported = ("kpId".equals(field) && q.getKpId() == null)
                    || ("answer".equals(field) && type == QuestionType.JUDGE && q.getAnswer() == null);
            if (!reported) {
                errors.add(msg);
            }
        });
        return q;
    }

    /** 整行都是空的（中间留了空行）就跳过。 */
    public static boolean isBlankRow(List<String> cells) {
        return cells.stream().allMatch(c -> c == null || c.isBlank());
    }

    /** 不填默认为 2（中）；认不出返回 null。 */
    static Integer parseDifficulty(String text) {
        return switch (text.trim()) {
            case "", "2", "中", "中等", "一般" -> 2;
            case "1", "易", "简单", "容易" -> 1;
            case "3", "难", "困难", "较难" -> 3;
            default -> null;
        };
    }

    private static String cell(List<String> cells, int index) {
        if (index >= cells.size() || cells.get(index) == null) {
            return "";
        }
        return cells.get(index).trim();
    }

    private static String emptyToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }
}
