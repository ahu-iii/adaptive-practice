package com.blaise.practice.model;

/**
 * 作答记录状态机（spec §3.3）：
 * 作答中 →（学生交卷 / 截止自动交卷）已交卷 →（只有客观题）已出分；
 * 已交卷 →（含简答题）待复核 →（教师复核完成）已出分。
 */
public enum SubmissionStatus {
    IN_PROGRESS("作答中", "info"),
    SUBMITTED("已交卷", "off"),
    PENDING_REVIEW("待复核", "warn"),
    GRADED("已出分", "ok");

    private final String label;
    private final String chip;

    SubmissionStatus(String label, String chip) {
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
