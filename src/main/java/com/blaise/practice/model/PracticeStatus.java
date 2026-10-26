package com.blaise.practice.model;

/**
 * 练习状态机（spec §3.2）：
 * 草稿 →（发布）已发布 →（定时任务，到截止时间）已截止 →（简答题全部复核）已出分；
 * 已发布 →（撤回，还没有学生开始作答）草稿。
 * “进行中”不单独存，由“已发布 + 当前时间在开始和截止之间”推出来，只作为说明文字显示，见 {@link Practice#phaseHintAt}。
 */
public enum PracticeStatus {
    DRAFT("草稿", "off"),
    PUBLISHED("已发布", "info"),
    CLOSED("已截止", "warn"),
    SCORED("已出分", "ok");

    private final String label;
    private final String chip;

    PracticeStatus(String label, String chip) {
        this.label = label;
        this.chip = chip;
    }

    public String getLabel() {
        return label;
    }

    public String getChip() {
        return chip;
    }
}
