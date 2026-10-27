package com.blaise.practice.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 一名学生在一个知识点上的掌握度（spec §8，简化模型）：
 * <pre>
 * 掌握度 = 正确率 × (1 − 复习中占比)
 * 正确率     = 练习里答对的题次 / 练习里作答的题次（只算客观题，复习时的作答不算）
 * 复习中占比 = 这个知识点下还在复习中的错题数 / 作答过的不同题目数
 * </pre>
 * 例：作答 10 题次、答对 7 次，涉及 8 道题，其中 2 道还在复习中 → 70% × (1 − 2/8) = 52.5%，显示 53%。
 * 错题都复习到“已掌握”后，掌握度等于正确率。没作答过的知识点没有掌握度（null）。
 */
public class KpMastery {

    /** 掌握度达到这个百分比算“掌握较好”。 */
    public static final int GOOD = 80;
    /** 低于这个百分比算“薄弱”。 */
    public static final int WEAK = 60;

    private final KnowledgePoint kp;
    private final int attempts;
    private final int correct;
    private final int questions;
    private final int reviewing;

    /**
     * @param attempts  作答题次
     * @param correct   答对题次
     * @param questions 作答过的不同题目数
     * @param reviewing 还在复习中的错题数
     */
    public KpMastery(KnowledgePoint kp, int attempts, int correct, int questions, int reviewing) {
        this.kp = kp;
        this.attempts = attempts;
        this.correct = correct;
        this.questions = questions;
        this.reviewing = reviewing;
    }

    /** 掌握度百分比（0–100，四舍五入）；没作答过返回 null。 */
    public static Integer percent(int attempts, int correct, int questions, int reviewing) {
        if (attempts <= 0 || questions <= 0) {
            return null;
        }
        BigDecimal accuracy = BigDecimal.valueOf(correct).divide(BigDecimal.valueOf(attempts), 6, RoundingMode.HALF_UP);
        BigDecimal reviewingShare = BigDecimal.valueOf(Math.min(reviewing, questions))
                .divide(BigDecimal.valueOf(questions), 6, RoundingMode.HALF_UP);
        return accuracy.multiply(BigDecimal.ONE.subtract(reviewingShare))
                .multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP)
                .intValue();
    }

    public Integer getPercent() {
        return percent(attempts, correct, questions, reviewing);
    }

    /** 正确率百分比；没作答过返回 null。 */
    public Integer getAccuracyPercent() {
        return attempts <= 0 ? null : (int) Math.round(correct * 100.0 / attempts);
    }

    /** 掌握较好 / 一般 / 薄弱；没作答过为空串。 */
    public String getLevelLabel() {
        Integer p = getPercent();
        return p == null ? "" : p >= GOOD ? "掌握较好" : p >= WEAK ? "一般" : "薄弱";
    }

    /** 状态标签颜色：薄弱用琥珀色（待处理），不用红色——红色只表示批改出的错。 */
    public String getLevelChip() {
        Integer p = getPercent();
        return p == null ? "off" : p >= GOOD ? "ok" : p >= WEAK ? "info" : "warn";
    }

    public KnowledgePoint getKp() {
        return kp;
    }

    public int getAttempts() {
        return attempts;
    }

    public int getCorrect() {
        return correct;
    }

    public int getQuestions() {
        return questions;
    }

    public int getReviewing() {
        return reviewing;
    }
}
