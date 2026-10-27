package com.blaise.practice.model;

/**
 * 错题状态机（spec §3.4）：
 * 第一次做错 → 复习中；复习中 →（连续答对达标 / 学生手动“我已掌握”）已掌握；
 * 复习中 / 已掌握 →（复习答错、在新练习里再次做错）复习中，阶段重置为 1。
 */
public enum WrongItemStatus {
    REVIEWING("复习中", "warn"),
    MASTERED("已掌握", "ok");

    private final String label;
    private final String chip;

    WrongItemStatus(String label, String chip) {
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
