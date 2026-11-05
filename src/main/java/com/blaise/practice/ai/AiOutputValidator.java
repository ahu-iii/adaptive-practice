package com.blaise.practice.ai;

import com.blaise.practice.model.ErrorType;
import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionSource;
import com.blaise.practice.model.QuestionStatus;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.service.QuestionValidator;
import com.blaise.practice.util.QuestionCodec;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;

/**
 * AI 输出的解析与校验（纯函数，有单元测试，spec §5）。AI 说什么都不直接信：
 * <ul>
 *     <li>简答题建议分：必须有数字分数，按 0.5 分取整后夹到 [0, 满分]；</li>
 *     <li>错因分析：error_type 必须在五类枚举里，explanation 不能为空；</li>
 *     <li>AI 出题：题型必须是要求的那种，字段不为空，再过一遍和手工录入相同的 {@link QuestionValidator}
 *     （单选恰好一个答案且在选项内、多选至少两个答案……），不合格的那道丢掉、计数。</li>
 * </ul>
 * 格式不对抛 {@link AiException}，由调用方按 spec 的兜底处理（标记失败 / 重试一次）。
 */
public final class AiOutputValidator {

    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    private AiOutputValidator() {
    }

    // ---------- 简答题判分建议 ----------

    /** 简答题建议分。hit / missing 是得分点和缺失点，comment 是给老师看的评语。 */
    public record GradeSuggestion(BigDecimal score, List<String> hitPoints, List<String> missingPoints, String comment) {
    }

    public static GradeSuggestion parseGrade(String content, BigDecimal full) throws AiException {
        JsonObject o = AiJson.extractObject(content);
        JsonElement scoreEl = o.get("score");
        if (scoreEl == null || scoreEl.isJsonNull()) {
            throw new AiException("缺少 score 字段");
        }
        BigDecimal raw;
        try {
            raw = new BigDecimal(scoreEl.getAsString().strip());
        } catch (NumberFormatException | UnsupportedOperationException | IllegalStateException e) {
            throw new AiException("score 不是数字：" + scoreEl);
        }
        return new GradeSuggestion(clampScore(raw, full), strings(o.get("hit_points")),
                strings(o.get("missing_points")), text(o.get("comment")));
    }

    /** 按 0.5 分四舍五入，再夹到 [0, 满分]，统一一位小数。“请给满分”写进答案里也越不过满分。 */
    public static BigDecimal clampScore(BigDecimal raw, BigDecimal full) {
        BigDecimal halves = raw.multiply(TWO).setScale(0, RoundingMode.HALF_UP).divide(TWO, 1, RoundingMode.UNNECESSARY);
        if (halves.signum() < 0) {
            halves = BigDecimal.ZERO;
        }
        if (halves.compareTo(full) > 0) {
            halves = full;
        }
        return halves.setScale(1, RoundingMode.HALF_UP);
    }

    // ---------- 错因分析 ----------

    public record Analysis(ErrorType errorType, String explanation, String tip) {
    }

    public static Analysis parseAnalysis(String content) throws AiException {
        JsonObject o = AiJson.extractObject(content);
        ErrorType type = ErrorType.parse(text(o.get("error_type")));
        if (type == null) {
            throw new AiException("error_type 不在五类错因里：" + o.get("error_type"));
        }
        String explanation = text(o.get("explanation"));
        if (explanation.isEmpty()) {
            throw new AiException("缺少 explanation");
        }
        return new Analysis(type, limit(explanation, 1000), limit(text(o.get("tip")), 500));
    }

    // ---------- AI 出题 ----------

    /**
     * 一次出题的校验结果。
     *
     * @param valid   合格的题，状态已设为待审核、来源 AI，还没入库
     * @param invalid 不合格丢掉的题数
     * @param reasons 每道不合格的原因（写进日志，方便调提示词）
     */
    public record GeneratedQuestions(List<Question> valid, int invalid, List<String> reasons) {
    }

    /**
     * @param type       要求的题型
     * @param difficulty 要求的难度（AI 返回的不一样也以要求的为准）
     */
    public static GeneratedQuestions parseQuestions(String content, QuestionType type, int difficulty,
                                                    long courseId, long kpId) throws AiException {
        return parseQuestions(content, type, difficulty, courseId, name -> kpId);
    }

    /**
     * @param kpOf 每道题 "kp" 字段（模型写的知识点名称，可能为空）→ 题目挂的知识点 id，
     *             见 {@link com.blaise.practice.service.KpClassifier#resolve}
     */
    public static GeneratedQuestions parseQuestions(String content, QuestionType type, int difficulty,
                                                    long courseId, ToLongFunction<String> kpOf) throws AiException {
        JsonObject root = AiJson.extractObject(content);
        JsonElement arr = root.get("questions");
        if (arr == null || !arr.isJsonArray()) {
            throw new AiException("缺少 questions 数组");
        }
        List<Question> valid = new ArrayList<>();
        List<String> reasons = new ArrayList<>();
        int index = 0;
        for (JsonElement e : arr.getAsJsonArray()) {
            index++;
            if (!e.isJsonObject()) {
                reasons.add("第 " + index + " 道不是对象");
                continue;
            }
            Question q = new Question();
            q.setCourseId(courseId);
            q.setKpId(kpOf.applyAsLong(text(e.getAsJsonObject().get("kp"))));
            q.setDifficulty(difficulty);
            q.setStatus(QuestionStatus.PENDING_REVIEW);
            q.setSource(QuestionSource.AI);
            String reason = fill(q, e.getAsJsonObject(), type);
            if (reason == null) {
                Map<String, String> errors = QuestionValidator.validate(q);
                if (!errors.isEmpty()) {
                    reason = String.join("；", errors.values());
                }
            }
            if (reason == null) {
                valid.add(q);
            } else {
                reasons.add("第 " + index + " 道：" + reason);
            }
        }
        return new GeneratedQuestions(valid, reasons.size(), reasons);
    }

    /** 把一道题的 JSON 填进 Question；字段缺失或题型不对返回原因，其余的交给 QuestionValidator。 */
    private static String fill(Question q, JsonObject o, QuestionType expected) {
        QuestionType type = QuestionType.parse(text(o.get("type")));
        if (type != expected) {
            return "题型不是要求的" + expected.getLabel() + "题";
        }
        q.setType(type);
        q.setStem(text(o.get("stem")));
        if (q.getStem().isEmpty()) {
            return "题干为空";
        }
        q.setAnalysis(text(o.get("analysis")));
        if (q.getAnalysis().isEmpty()) {
            return "没有解析";
        }
        JsonElement answer = o.get("answer");
        if (answer == null || answer.isJsonNull()) {
            return "没有答案";
        }
        switch (type) {
            case SINGLE, MULTIPLE -> {
                List<String> options = optionTexts(o.get("options"));
                q.setOptionsJson(QuestionCodec.toOptionsJson(QuestionCodec.buildOptions(options)));
                q.setAnswer(QuestionCodec.normalizeChoiceAnswer(answer.isJsonArray()
                        ? String.join(",", strings(answer)) : text(answer)));
            }
            case JUDGE -> {
                String judge = QuestionCodec.parseJudge(text(answer));
                if (judge == null) {
                    return "判断题答案只能是对或错";
                }
                q.setAnswer(judge);
            }
            case BLANK -> {
                List<List<String>> blanks = new ArrayList<>();
                if (answer.isJsonArray()) {
                    for (JsonElement blank : answer.getAsJsonArray()) {
                        List<String> alternatives = blank.isJsonArray() ? strings(blank) : List.of(text(blank));
                        blanks.add(alternatives.stream().filter(s -> !s.isEmpty()).distinct().toList());
                    }
                } else {
                    blanks.add(List.of(text(answer)));
                }
                q.setAnswer(QuestionCodec.toBlanksJson(blanks));
            }
            case SHORT -> q.setAnswer(text(answer));
        }
        return null;
    }

    /** 选项可以是字符串数组，也可以是 [{"key":"A","text":"…"}]；去掉模型自己加的“A.”“B、”前缀。 */
    private static List<String> optionTexts(JsonElement el) {
        List<String> texts = new ArrayList<>();
        if (el == null || !el.isJsonArray()) {
            return texts;
        }
        for (JsonElement e : el.getAsJsonArray()) {
            String t = e.isJsonObject() ? text(e.getAsJsonObject().get("text")) : text(e);
            texts.add(t.replaceFirst("^[A-Fa-f]\\s*[.、:：)）]\\s*", ""));
        }
        return texts;
    }

    // ---------- 小工具 ----------

    private static String text(JsonElement e) {
        if (e == null || e.isJsonNull()) {
            return "";
        }
        if (e.isJsonPrimitive()) {
            return e.getAsString().strip();
        }
        return e.toString();
    }

    private static List<String> strings(JsonElement e) {
        List<String> list = new ArrayList<>();
        if (e == null || e.isJsonNull()) {
            return list;
        }
        if (!e.isJsonArray()) {
            String t = text(e);
            if (!t.isEmpty()) {
                list.add(t);
            }
            return list;
        }
        JsonArray arr = e.getAsJsonArray();
        for (JsonElement item : arr) {
            String t = text(item);
            if (!t.isEmpty()) {
                list.add(limit(t, 300));
            }
        }
        return list;
    }

    private static String limit(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
