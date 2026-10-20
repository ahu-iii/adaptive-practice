package com.blaise.practice.service;

import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionOption;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.util.QuestionCodec;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 题目内容校验（纯规则，不查数据库）。手工录入、Excel 导入、以后的 AI 出题共用这一套。
 * 返回“字段 → 错误提示”，为空表示通过；字段名和表单里的 name 对应，方便在输入框下方显示。
 */
public final class QuestionValidator {

    public static final int MAX_TEXT = 2000;
    public static final int MAX_OPTION_TEXT = 500;

    private QuestionValidator() {
    }

    public static Map<String, String> validate(Question q) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (q.getKpId() == null) {
            errors.put("kpId", "请选择知识点");
        }
        if (q.getDifficulty() < 1 || q.getDifficulty() > 3) {
            errors.put("difficulty", "难度只能是易、中、难");
        }
        if (isBlank(q.getStem())) {
            errors.put("stem", "请填写题干");
        } else if (q.getStem().length() > MAX_TEXT) {
            errors.put("stem", "题干不能超过 " + MAX_TEXT + " 字");
        }
        if (q.getAnalysis() != null && q.getAnalysis().length() > MAX_TEXT) {
            errors.put("analysis", "解析不能超过 " + MAX_TEXT + " 字");
        }
        QuestionType type = q.getType();
        if (type == null) {
            errors.put("type", "请选择题型");
            return errors;
        }
        if (type.isChoice()) {
            validateChoice(q, errors);
        } else {
            validateNonChoice(q, errors);
        }
        return errors;
    }

    private static void validateChoice(Question q, Map<String, String> errors) {
        List<QuestionOption> options = QuestionCodec.parseOptions(q.getOptionsJson());
        if (options.size() < QuestionCodec.MIN_OPTIONS) {
            errors.put("options", "选择题至少要有 " + QuestionCodec.MIN_OPTIONS + " 个选项");
        } else if (options.size() > QuestionCodec.MAX_OPTIONS) {
            errors.put("options", "选项最多 " + QuestionCodec.MAX_OPTIONS + " 个（A–F）");
        } else {
            for (int i = 0; i < options.size(); i++) {
                QuestionOption o = options.get(i);
                String expectedKey = QuestionCodec.OPTION_KEYS.get(i);
                if (!expectedKey.equals(o.getKey())) {
                    errors.put("options", "选项要按 A、B、C… 的顺序排列");
                    break;
                }
                if (isBlank(o.getText())) {
                    errors.put("options", "选项 " + expectedKey + " 没有填写内容，选项要从 A 开始连续填写");
                    break;
                }
                if (o.getText().length() > MAX_OPTION_TEXT) {
                    errors.put("options", "选项 " + expectedKey + " 不能超过 " + MAX_OPTION_TEXT + " 字");
                    break;
                }
            }
        }

        Set<String> keys = QuestionCodec.answerKeys(q.getAnswer());
        if (keys.isEmpty()) {
            errors.put("answer", "请选出正确答案");
            return;
        }
        for (String key : keys) {
            if (!key.matches("[A-Z]")) {
                errors.put("answer", "答案只能填选项字母，例如 A 或 A,C");
                return;
            }
            if (options.stream().noneMatch(o -> key.equals(o.getKey()))) {
                errors.put("answer", "答案 " + key + " 不在选项里");
                return;
            }
        }
        if (q.getType() == QuestionType.SINGLE && keys.size() != 1) {
            errors.put("answer", "单选题只能有一个正确答案");
        } else if (q.getType() == QuestionType.MULTIPLE && keys.size() < 2) {
            errors.put("answer", "多选题至少要有两个正确答案，只有一个的请改成单选题");
        }
    }

    private static void validateNonChoice(Question q, Map<String, String> errors) {
        if (!QuestionCodec.parseOptions(q.getOptionsJson()).isEmpty()) {
            errors.put("options", q.getType().getLabel() + "题不需要选项");
        }
        String answer = q.getAnswer();
        switch (q.getType()) {
            case JUDGE -> {
                if (!"T".equals(answer) && !"F".equals(answer)) {
                    errors.put("answer", "判断题答案只能是“对”或“错”");
                }
            }
            case BLANK -> {
                List<List<String>> blanks = QuestionCodec.parseBlanks(answer);
                if (blanks.isEmpty() || blanks.stream().anyMatch(List::isEmpty)) {
                    errors.put("answer", "请填写每个空的答案，每行一个空");
                } else if (answer.length() > MAX_TEXT) {
                    errors.put("answer", "答案不能超过 " + MAX_TEXT + " 字");
                }
            }
            case SHORT -> {
                if (isBlank(answer)) {
                    errors.put("answer", "请填写参考答案，复核简答题时要对照它给分");
                } else if (answer.length() > MAX_TEXT) {
                    errors.put("answer", "参考答案不能超过 " + MAX_TEXT + " 字");
                }
            }
            default -> {
            }
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
