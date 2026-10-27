package com.blaise.practice.service;

import com.blaise.practice.model.PaperQuestion;
import com.blaise.practice.model.QuestionOption;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.util.JsonUtil;
import com.blaise.practice.util.QuestionCodec;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * 学生答案的整理规则（纯函数，有单元测试）。
 * 存进 answer_record.answer 的格式和题库里的标准答案一致，判分时可以直接比较：
 * 单选 "B"、多选 "A,C"（按字母排序）、判断 "T" / "F"、填空 JSON 数组 ["a","b"]（每个空一项）、简答原文。
 */
public final class AnswerRules {

    public static final int MAX_SHORT_LENGTH = 5000;
    public static final int MAX_BLANK_LENGTH = 200;

    private AnswerRules() {
    }

    /**
     * 把页面提交的原始值整理成存储格式；什么都没填返回 null（表示这题未作答）。
     * 选项不存在、空数不对这类情况只可能是请求被改过，抛 BizException。
     *
     * @param values 单选、判断、简答取第一个值；多选是勾选的选项；填空按顺序每个空一个值
     */
    public static String normalize(PaperQuestion q, List<String> values) {
        List<String> vals = values == null ? List.of() : values;
        return switch (q.getType()) {
            case SINGLE -> {
                String key = upper(single(q, vals));
                if (key.isEmpty()) {
                    yield null;
                }
                requireOption(q, key);
                yield key;
            }
            case MULTIPLE -> {
                Set<String> keys = new TreeSet<>();
                for (String v : vals) {
                    String key = upper(v);
                    if (!key.isEmpty()) {
                        requireOption(q, key);
                        keys.add(key);
                    }
                }
                yield keys.isEmpty() ? null : String.join(",", keys);
            }
            case JUDGE -> {
                String raw = single(q, vals).strip();
                if (raw.isEmpty()) {
                    yield null;
                }
                String judge = QuestionCodec.parseJudge(raw);
                if (judge == null) {
                    throw invalid(q);
                }
                yield judge;
            }
            case BLANK -> {
                if (vals.size() != q.getBlankCount()) {
                    throw invalid(q);
                }
                List<String> blanks = new ArrayList<>();
                for (String v : vals) {
                    String text = v == null ? "" : v.strip();
                    if (text.length() > MAX_BLANK_LENGTH) {
                        throw new BizException("第 " + q.getSeq() + " 题每个空最多填 " + MAX_BLANK_LENGTH + " 个字");
                    }
                    blanks.add(text);
                }
                yield blanks.stream().allMatch(String::isEmpty) ? null : JsonUtil.toJson(blanks);
            }
            case SHORT -> {
                String text = single(q, vals);
                if (text.isBlank()) {
                    yield null;
                }
                if (text.length() > MAX_SHORT_LENGTH) {
                    throw new BizException("第 " + q.getSeq() + " 题最多写 " + MAX_SHORT_LENGTH + " 个字，现在是 " + text.length() + " 个");
                }
                // 简答保留学生原来的换行和缩进，只去掉首尾空行
                yield text.strip();
            }
        };
    }

    /** 存储格式 → 显示文字：判断题写“对 / 错”，填空每空用“；”隔开、没填的空写“（空）”，其余原样；null 返回空串。 */
    public static String displayText(QuestionType type, String answer) {
        if (answer == null) {
            return "";
        }
        return switch (type) {
            case JUDGE -> "T".equals(answer) ? "对" : "F".equals(answer) ? "错" : answer;
            case BLANK -> PaperQuestion.parseBlankAnswers(answer).stream()
                    .map(b -> b == null || b.isBlank() ? "（空）" : b)
                    .collect(Collectors.joining("；"));
            default -> answer;
        };
    }

    private static String single(PaperQuestion q, List<String> vals) {
        if (vals.size() > 1) {
            throw invalid(q);
        }
        return vals.isEmpty() || vals.get(0) == null ? "" : vals.get(0);
    }

    private static String upper(String v) {
        return v == null ? "" : v.strip().toUpperCase(Locale.ROOT);
    }

    private static void requireOption(PaperQuestion q, String key) {
        Set<String> keys = q.getOptions().stream().map(QuestionOption::getKey).collect(Collectors.toSet());
        if (!keys.contains(key)) {
            throw invalid(q);
        }
    }

    private static BizException invalid(PaperQuestion q) {
        return new BizException("第 " + q.getSeq() + " 题的答案格式不对，请刷新页面后重新作答");
    }
}
