package com.blaise.practice.service;

import com.blaise.practice.util.Env;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 错题的复习计划（spec §3.4，简化版艾宾浩斯，纯规则，有单元测试）：
 * <ul>
 *     <li>间隔：第 1 阶段隔 1 天，之后 2、4、7、15 天，配置项 REVIEW_INTERVALS_DAYS（逗号分隔的天数）。</li>
 *     <li>复习答对：进入下一阶段；连续答对 REVIEW_MASTER_STREAK 次（默认 3）变为已掌握，不再安排复习。</li>
 *     <li>复习答错、或在新练习里再次做错：阶段重置为 1，连续答对清零，明天再复习。</li>
 * </ul>
 * 复习日按天算：到期时间取那一天的 0 点，当天任何时候打开“今日复习”都能看到。
 */
public final class ReviewSchedule {

    public static final String DEFAULT_INTERVALS = "1,2,4,7,15";
    public static final int DEFAULT_MASTER_STREAK = 3;

    private static final ReviewSchedule CONFIGURED = of(Env.get("REVIEW_INTERVALS_DAYS", DEFAULT_INTERVALS),
            Env.getInt("REVIEW_MASTER_STREAK", DEFAULT_MASTER_STREAK));

    private final List<Integer> intervals;
    private final int masterStreak;

    private ReviewSchedule(List<Integer> intervals, int masterStreak) {
        this.intervals = intervals;
        this.masterStreak = masterStreak;
    }

    public static ReviewSchedule configured() {
        return CONFIGURED;
    }

    /** 只给间隔，连续答对次数用默认的 3。 */
    public static ReviewSchedule parse(String text) {
        return of(text, DEFAULT_MASTER_STREAK);
    }

    /** 解析“1,2,4,7,15”；天数必须是正整数且递增，连续答对次数至少 1，否则启动时就报错，不带着错误配置运行。 */
    public static ReviewSchedule of(String text, int masterStreak) {
        if (masterStreak < 1) {
            throw new IllegalStateException("REVIEW_MASTER_STREAK 至少是 1，现在是：" + masterStreak);
        }
        List<Integer> days = new ArrayList<>();
        for (String part : text.split("[,，\\s]+")) {
            if (part.isEmpty()) {
                continue;
            }
            int d;
            try {
                d = Integer.parseInt(part);
            } catch (NumberFormatException e) {
                throw new IllegalStateException("REVIEW_INTERVALS_DAYS 只能写天数，例如 " + DEFAULT_INTERVALS + "，现在是：" + text);
            }
            if (d <= 0 || (!days.isEmpty() && d <= days.get(days.size() - 1))) {
                throw new IllegalStateException("REVIEW_INTERVALS_DAYS 的天数必须是递增的正整数，现在是：" + text);
            }
            days.add(d);
        }
        if (days.isEmpty()) {
            throw new IllegalStateException("REVIEW_INTERVALS_DAYS 至少要有一个天数");
        }
        return new ReviewSchedule(List.copyOf(days), masterStreak);
    }

    /** 一共几个阶段。 */
    public int stages() {
        return intervals.size();
    }

    /** 处在第 stage 阶段（从 1 开始）时，下次复习的时间。超出最后一阶段按最后一个间隔算。 */
    public LocalDateTime nextReviewAt(int stage, LocalDateTime now) {
        int index = Math.min(Math.max(stage, 1), intervals.size()) - 1;
        return now.toLocalDate().plusDays(intervals.get(index)).atStartOfDay();
    }

    /** 连续答对几次算掌握。 */
    public int masterStreak() {
        return masterStreak;
    }

    /**
     * 复习一次之后的新进度。
     *
     * @param stage   当前阶段（从 1 开始）
     * @param streak  当前连续答对次数
     * @param correct 这次是否答对
     */
    public Progress afterReview(int stage, int streak, boolean correct, LocalDateTime now) {
        if (!correct) {
            return new Progress(false, 1, 0, nextReviewAt(1, now));
        }
        int nextStage = Math.min(stage + 1, intervals.size());
        int nextStreak = streak + 1;
        if (nextStreak >= masterStreak) {
            return new Progress(true, nextStage, nextStreak, null);
        }
        return new Progress(false, nextStage, nextStreak, nextReviewAt(nextStage, now));
    }

    /** 复习后的进度：已掌握时 nextReviewAt 为 null。 */
    public record Progress(boolean mastered, int stage, int streak, LocalDateTime nextReviewAt) {
    }
}
