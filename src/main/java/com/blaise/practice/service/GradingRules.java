package com.blaise.practice.service;

import com.blaise.practice.model.PaperQuestion;
import com.blaise.practice.model.QuestionType;
import com.blaise.practice.util.QuestionCodec;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 客观题判分规则（纯函数，有单元测试，spec §4）：
 * <ul>
 *     <li>单选、判断：精确匹配。</li>
 *     <li>多选：全对满分；少选（选的都对但没选全）得一半；有错选得 0 分。</li>
 *     <li>填空：分值按空数平分，答对几空得几份；每空可以有多个可接受答案，比较前做归一化（{@link #normalizeBlank}）。</li>
 * </ul>
 * 部分得分（少选、填空没全对）按 0.5 分向下取整，和分值的精度 DECIMAL(5,1)、最小分值 0.5 一致。
 * 只有拿到满分才算“答对”，其余（包括部分得分、没作答）都算答错，进错题本。
 * 简答题不自动判分，由教师复核（AI 先给建议分，见 ShortAnswerService）；没作答的简答题直接判 0 分、算答错。
 * <p>
 * 学生答案和标准答案的存储格式相同（见 {@link AnswerRules}），这里直接比较。
 */
public final class GradingRules {

    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    private GradingRules() {
    }

    /** 一道客观题的判分结果。 */
    public record Mark(boolean correct, BigDecimal score) {
    }

    /**
     * @param standard 快照里的标准答案
     * @param answer   学生答案，没作答为 null
     * @param full     这道题的分值
     * @return 判分结果；作答了的简答题返回 null（不自动判）
     */
    public static Mark grade(QuestionType type, String standard, String answer, BigDecimal full) {
        BigDecimal fullScore = full.setScale(1, RoundingMode.UNNECESSARY);
        return switch (type) {
            case SINGLE, JUDGE -> {
                Set<String> mine = keys(answer);
                yield !mine.isEmpty() && mine.equals(keys(standard)) ? right(fullScore) : wrong();
            }
            case MULTIPLE -> {
                Set<String> mine = keys(answer);
                Set<String> std = keys(standard);
                if (mine.isEmpty() || !std.containsAll(mine)) {
                    yield wrong();
                }
                yield mine.equals(std) ? right(fullScore) : new Mark(false, floorToHalf(fullScore.divide(TWO)));
            }
            case BLANK -> gradeBlanks(standard, answer, fullScore);
            // 简答题没作答直接 0 分，作答了的等教师复核（AI 先给建议分）
            case SHORT -> answer == null || answer.isBlank() ? wrong() : null;
        };
    }

    private static Mark gradeBlanks(String standard, String answer, BigDecimal full) {
        List<List<String>> std = QuestionCodec.parseBlanks(standard);
        if (std.isEmpty()) {
            return wrong();
        }
        List<String> mine = PaperQuestion.parseBlankAnswers(answer);
        int correct = 0;
        for (int i = 0; i < std.size(); i++) {
            String given = i < mine.size() ? normalizeBlank(mine.get(i)) : "";
            if (!given.isEmpty() && std.get(i).stream().map(GradingRules::normalizeBlank).anyMatch(given::equals)) {
                correct++;
            }
        }
        if (correct == std.size()) {
            return right(full);
        }
        BigDecimal part = full.multiply(BigDecimal.valueOf(correct)).divide(BigDecimal.valueOf(std.size()), 4, RoundingMode.DOWN);
        return new Mark(false, floorToHalf(part));
    }

    /**
     * 填空比较前的归一化：全角转半角（含全角空格）、去首尾空格、英文忽略大小写。
     * 学生答案存的是原样输入（例如全角的 ｃｏｎｔｉｎｕｅ），到判分时才归一化。
     */
    public static String normalizeBlank(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            if (c == '　') {
                sb.append(' ');
            } else if (c >= '！' && c <= '～') {
                sb.append((char) (c - 0xFEE0));
            } else {
                sb.append(c);
            }
        }
        return sb.toString().strip().toLowerCase(Locale.ROOT);
    }

    /** 按 0.5 分向下取整：1.25 → 1.0，2.5 → 2.5，0.3 → 0.0。 */
    static BigDecimal floorToHalf(BigDecimal score) {
        return score.multiply(TWO).setScale(0, RoundingMode.FLOOR).divide(TWO).setScale(1, RoundingMode.UNNECESSARY);
    }

    private static Set<String> keys(String answer) {
        return QuestionCodec.answerKeys(answer).stream()
                .map(k -> k.toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());
    }

    private static Mark right(BigDecimal full) {
        return new Mark(true, full);
    }

    private static Mark wrong() {
        return new Mark(false, BigDecimal.ZERO.setScale(1));
    }
}
