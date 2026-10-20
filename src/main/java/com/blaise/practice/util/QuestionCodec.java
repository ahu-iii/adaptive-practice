package com.blaise.practice.util;

import com.blaise.practice.model.QuestionOption;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * 题目字段的存储格式与编辑格式互转（纯函数，便于单元测试）：
 * <ul>
 *     <li>选项：options_json ⇄ List&lt;QuestionOption&gt;</li>
 *     <li>选择题答案：“c, a”“AC” → “A,C”（大写、去重、按字母排序）</li>
 *     <li>判断题答案：对/错/T/F/√/× … → T / F</li>
 *     <li>填空题答案：JSON 数组 [["destroy","destroy()"],["init"]] ⇄ 每行一个空、同一空的多个答案用 | 分隔</li>
 * </ul>
 */
public final class QuestionCodec {

    public static final List<String> OPTION_KEYS = List.of("A", "B", "C", "D", "E", "F");
    public static final int MIN_OPTIONS = 2;
    public static final int MAX_OPTIONS = OPTION_KEYS.size();

    /** 同一个空的多个可接受答案之间的分隔符（半角、全角竖线都认）。 */
    private static final String ALTERNATIVE_SEPARATOR = "[|｜]";

    private QuestionCodec() {
    }

    // ---------- 选项 ----------

    public static List<QuestionOption> parseOptions(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<QuestionOption> list = JsonUtil.gson().fromJson(json, new TypeToken<List<QuestionOption>>() {
            }.getType());
            return list == null ? List.of() : list;
        } catch (JsonParseException e) {
            return List.of();
        }
    }

    /** 没有选项时存 NULL（判断、填空、简答）。 */
    public static String toOptionsJson(List<QuestionOption> options) {
        return options == null || options.isEmpty() ? null : JsonUtil.toJson(options);
    }

    /**
     * 按 A、B、C… 的顺序把选项文字组装成选项列表，去掉末尾连续的空选项；
     * 中间的空选项保留（文字为空），交给校验器提示“选项 C 没有填写内容”。
     */
    public static List<QuestionOption> buildOptions(List<String> texts) {
        List<String> trimmed = new ArrayList<>();
        for (String t : texts) {
            trimmed.add(t == null ? "" : t.trim());
        }
        int last = trimmed.size() - 1;
        while (last >= 0 && trimmed.get(last).isEmpty()) {
            last--;
        }
        List<QuestionOption> options = new ArrayList<>();
        for (int i = 0; i <= last && i < MAX_OPTIONS; i++) {
            options.add(new QuestionOption(OPTION_KEYS.get(i), trimmed.get(i)));
        }
        return options;
    }

    // ---------- 选择题答案 ----------

    /**
     * 统一成“A,C”的形式。分隔符可以是逗号、顿号、空格，也可以不分隔（“ACD”）。
     * 含有非字母的片段原样保留，由校验器报错。
     */
    public static String normalizeChoiceAnswer(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        Set<String> keys = new TreeSet<>();
        for (String token : raw.trim().toUpperCase(Locale.ROOT).split("[\\s,，、;；]+")) {
            if (token.isEmpty()) {
                continue;
            }
            if (token.chars().allMatch(c -> c >= 'A' && c <= 'Z')) {
                token.chars().forEach(c -> keys.add(String.valueOf((char) c)));
            } else {
                keys.add(token);
            }
        }
        return String.join(",", keys);
    }

    public static Set<String> answerKeys(String answer) {
        if (answer == null || answer.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(answer.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // ---------- 判断题答案 ----------

    /** 认不出返回 null。 */
    public static String parseJudge(String raw) {
        if (raw == null) {
            return null;
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "T", "TRUE", "对", "正确", "是", "√", "✓", "Y" -> "T";
            case "F", "FALSE", "错", "错误", "否", "×", "✗", "X", "N" -> "F";
            default -> null;
        };
    }

    // ---------- 填空题答案 ----------

    public static List<List<String>> parseBlanks(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<List<String>> blanks = JsonUtil.gson().fromJson(json, new TypeToken<List<List<String>>>() {
            }.getType());
            return blanks == null ? List.of() : blanks;
        } catch (JsonParseException e) {
            return List.of();
        }
    }

    /**
     * 把编辑格式解析成每个空的可接受答案列表。
     *
     * @param text           例如“destroy | destroy()\ninit”
     * @param blankSeparator 空与空之间的分隔符正则：表单里是换行，Excel 里是分号
     */
    public static List<List<String>> splitBlanks(String text, String blankSeparator) {
        List<List<String>> blanks = new ArrayList<>();
        if (text == null) {
            return blanks;
        }
        for (String part : text.split(blankSeparator)) {
            List<String> alternatives = new ArrayList<>();
            for (String alt : part.split(ALTERNATIVE_SEPARATOR)) {
                String a = alt.trim();
                if (!a.isEmpty() && !alternatives.contains(a)) {
                    alternatives.add(a);
                }
            }
            if (!alternatives.isEmpty()) {
                blanks.add(alternatives);
            }
        }
        return blanks;
    }

    public static String toBlanksJson(List<List<String>> blanks) {
        return JsonUtil.toJson(blanks);
    }

    /** 表单里的多行文本 → 存储用的 JSON。 */
    public static String blankLinesToJson(String text) {
        return toBlanksJson(splitBlanks(text, "\\R"));
    }

    /** 存储用的 JSON → 表单里的多行文本。 */
    public static String toBlankLines(String json) {
        return parseBlanks(json).stream()
                .map(alternatives -> String.join(" | ", alternatives))
                .collect(Collectors.joining("\n"));
    }
}
