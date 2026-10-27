package com.blaise.practice.service;

import com.blaise.practice.util.Env;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 错题的复习间隔（spec §3.4，简化版艾宾浩斯）：第 1 阶段隔 1 天，之后 2、4、7、15 天。
 * 间隔写在配置项 REVIEW_INTERVALS_DAYS（逗号分隔的天数），默认 1,2,4,7,15。
 * 复习日按天算：到期时间取那一天的 0 点，当天任何时候打开“今日复习”都能看到。
 */
public final class ReviewSchedule {

    public static final String DEFAULT_INTERVALS = "1,2,4,7,15";

    private static final ReviewSchedule CONFIGURED = parse(Env.get("REVIEW_INTERVALS_DAYS", DEFAULT_INTERVALS));

    private final List<Integer> intervals;

    private ReviewSchedule(List<Integer> intervals) {
        this.intervals = intervals;
    }

    public static ReviewSchedule configured() {
        return CONFIGURED;
    }

    /** 解析“1,2,4,7,15”；天数必须是正整数且递增，否则启动时就报错，不带着错误配置运行。 */
    public static ReviewSchedule parse(String text) {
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
        return new ReviewSchedule(List.copyOf(days));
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
}
