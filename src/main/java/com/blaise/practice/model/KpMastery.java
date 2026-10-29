package com.blaise.practice.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * 一名学生在一个知识点上的掌握度（spec §8，简化模型），两个因子都按不同题目数算：
 * <pre>
 * 掌握度 = (最近一次答对的题数 / 作答过的题数) × (1 − 复习中的题数 / 作答过的题数)
 * </pre>
 * <ul>
 *     <li>作答过的题：在已交卷练习里出现过（没作答也算，判 0 分），或者在今日复习、专项练习里做过的不同题目；
 *     还没判分的简答题不算。</li>
 *     <li>最近一次：练习作答（交卷时间）、复习记录（复习时间）、专项练习（作答时间）里最晚的那一次，见 {@link #tally}。</li>
 *     <li>复习中的题：错题本里状态为“复习中”的题。</li>
 * </ul>
 * 例：作答过 8 道题，其中 5 道最近一次答对，2 道还在复习中 → 5/8 × (1 − 2/8) = 46.875%，显示 47%。
 * 错题都复习到“已掌握”后（最近一次都答对、没有复习中的题）可以到 100%；复习中但最近一次答对的题，仍会被第二个因子打折。
 * 已知的局限：练习里第一次就蒙对的题不会进错题本，无法识别，会被高估。
 */
public class KpMastery {

    /** 掌握度达到这个百分比算“掌握较好”。 */
    public static final int GOOD = 80;
    /** 低于这个百分比算“薄弱”。 */
    public static final int WEAK = 60;

    private final KnowledgePoint kp;
    private final int questions;
    private final int latestCorrect;
    private final int reviewing;

    /**
     * @param questions     作答过的不同题目数
     * @param latestCorrect 其中最近一次答对的题数
     * @param reviewing     还在复习中的错题数
     */
    public KpMastery(KnowledgePoint kp, int questions, int latestCorrect, int reviewing) {
        this.kp = kp;
        this.questions = questions;
        this.latestCorrect = latestCorrect;
        this.reviewing = reviewing;
    }

    /** 掌握度百分比（0–100，四舍五入）；没作答过返回 null。 */
    public static Integer percent(int questions, int latestCorrect, int reviewing) {
        if (questions <= 0) {
            return null;
        }
        BigDecimal q = BigDecimal.valueOf(questions);
        BigDecimal accuracy = BigDecimal.valueOf(Math.min(latestCorrect, questions)).divide(q, 6, RoundingMode.HALF_UP);
        BigDecimal reviewingShare = BigDecimal.valueOf(Math.min(reviewing, questions)).divide(q, 6, RoundingMode.HALF_UP);
        return accuracy.multiply(BigDecimal.ONE.subtract(reviewingShare))
                .multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP)
                .intValue();
    }

    /** 一次判过分的作答：练习里的一道客观题，或者今日复习里的一次复习。 */
    public record Attempt(long questionId, long kpId, boolean correct, LocalDateTime at, boolean review) {
    }

    /**
     * 按题取最近一次作答，再按知识点（题目直接挂的那个）汇总：kpId → [作答过的题数, 最近一次答对的题数]。
     * 时间相同时算复习那次（复习总在练习之后）。
     */
    public static Map<Long, int[]> tally(Collection<Attempt> attempts) {
        Map<Long, int[]> byKp = new HashMap<>();
        for (Attempt a : latest(attempts).values()) {
            int[] counts = byKp.computeIfAbsent(a.kpId(), k -> new int[2]);
            counts[0]++;
            if (a.correct()) {
                counts[1]++;
            }
        }
        return byKp;
    }

    /** 每道题最近一次作答：questionId → 那一次。专项练习按它判断“做过没有、最近一次答对没有”。 */
    public static Map<Long, Attempt> latest(Collection<Attempt> attempts) {
        Map<Long, Attempt> latest = new HashMap<>();
        for (Attempt a : attempts) {
            latest.merge(a.questionId(), a, (old, cur) -> isLater(cur, old) ? cur : old);
        }
        return latest;
    }

    private static boolean isLater(Attempt a, Attempt b) {
        int byTime = a.at().compareTo(b.at());
        return byTime != 0 ? byTime > 0 : a.review() && !b.review();
    }

    public Integer getPercent() {
        return percent(questions, latestCorrect, reviewing);
    }

    /** 最近一次答对的比例；没作答过返回 null。 */
    public Integer getAccuracyPercent() {
        return questions <= 0 ? null : (int) Math.round(latestCorrect * 100.0 / questions);
    }

    /** 掌握较好 / 一般 / 薄弱；没作答过为空串。 */
    public String getLevelLabel() {
        return levelLabel(getPercent());
    }

    /** 状态标签颜色：薄弱用琥珀色（待处理），不用红色——红色只表示批改出的错。 */
    public String getLevelChip() {
        return levelChip(getPercent());
    }

    /** 掌握较好 / 一般 / 薄弱；null 为空串。教师统计页的全班平均也按这个分档。 */
    public static String levelLabel(Integer percent) {
        return percent == null ? "" : percent >= GOOD ? "掌握较好" : percent >= WEAK ? "一般" : "薄弱";
    }

    public static String levelChip(Integer percent) {
        return percent == null ? "off" : percent >= GOOD ? "ok" : percent >= WEAK ? "info" : "warn";
    }

    /** 薄弱：作答过且掌握度低于 {@link #WEAK}。 */
    public boolean isWeak() {
        Integer p = getPercent();
        return p != null && p < WEAK;
    }

    public KnowledgePoint getKp() {
        return kp;
    }

    public int getQuestions() {
        return questions;
    }

    public int getLatestCorrect() {
        return latestCorrect;
    }

    public int getReviewing() {
        return reviewing;
    }
}
