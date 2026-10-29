package com.blaise.practice.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * 全班在一个知识点上的掌握情况（教师统计页）：每名选课学生先按 {@link KpMastery} 算出自己的掌握度，再在全班汇总。
 * <ul>
 *     <li>平均掌握度：只平均作答过这个知识点的学生，没作答过的不算 0 分，否则会把“没练过”和“没掌握”混在一起；</li>
 *     <li>薄弱人数：掌握度低于 {@link KpMastery#WEAK} 的学生数。</li>
 * </ul>
 * 例：5 名学生里 3 人作答过，掌握度 40%、75%、90% → 平均 68%（一般），薄弱 1 人，2 人还没作答。
 */
public class ClassMastery {

    private final KnowledgePoint kp;
    private final int enrolled;
    private final int answered;
    private final Integer average;
    private final int weak;

    private ClassMastery(KnowledgePoint kp, int enrolled, int answered, Integer average, int weak) {
        this.kp = kp;
        this.enrolled = enrolled;
        this.answered = answered;
        this.average = average;
        this.weak = weak;
    }

    /**
     * @param percents 每名选课学生在这个知识点上的掌握度，没作答过的为 null；列表长度就是选课人数
     */
    public static ClassMastery of(KnowledgePoint kp, List<Integer> percents) {
        List<Integer> answered = percents.stream().filter(Objects::nonNull).toList();
        Integer average = null;
        if (!answered.isEmpty()) {
            int sum = answered.stream().mapToInt(Integer::intValue).sum();
            average = BigDecimal.valueOf(sum)
                    .divide(BigDecimal.valueOf(answered.size()), 0, RoundingMode.HALF_UP)
                    .intValue();
        }
        int weak = (int) answered.stream().filter(p -> p < KpMastery.WEAK).count();
        return new ClassMastery(kp, percents.size(), answered.size(), average, weak);
    }

    public KnowledgePoint getKp() {
        return kp;
    }

    /** 选课人数。 */
    public int getEnrolled() {
        return enrolled;
    }

    /** 作答过这个知识点的学生数。 */
    public int getAnswered() {
        return answered;
    }

    /** 平均掌握度（0–100）；没人作答过为 null。 */
    public Integer getAverage() {
        return average;
    }

    public int getWeak() {
        return weak;
    }

    public String getLevelLabel() {
        return KpMastery.levelLabel(average);
    }

    public String getLevelChip() {
        return KpMastery.levelChip(average);
    }
}
