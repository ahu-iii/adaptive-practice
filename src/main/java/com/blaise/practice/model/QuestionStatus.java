package com.blaise.practice.model;

/**
 * 题目状态机（spec §3.1）：
 * 手工新建 / 导入 → 已启用；AI 生成 → 待审核 → 已启用 / 已驳回；已启用 ⇄ 已停用。
 * chip 对应设计系统里状态标签的颜色（.chip-ok 等）。
 */
public enum QuestionStatus {
    PENDING_REVIEW("待审核", "warn"),
    ENABLED("已启用", "ok"),
    REJECTED("已驳回", "err"),
    DISABLED("已停用", "off");

    private final String label;
    private final String chip;

    QuestionStatus(String label, String chip) {
        this.label = label;
        this.chip = chip;
    }

    public String getLabel() {
        return label;
    }

    public String getChip() {
        return chip;
    }

    /** 状态机允许的转换；不在表里的一律拒绝。 */
    public boolean canChangeTo(QuestionStatus target) {
        return switch (this) {
            case PENDING_REVIEW -> target == ENABLED || target == REJECTED;
            case ENABLED -> target == DISABLED;
            case DISABLED -> target == ENABLED;
            case REJECTED -> false;
        };
    }
}
