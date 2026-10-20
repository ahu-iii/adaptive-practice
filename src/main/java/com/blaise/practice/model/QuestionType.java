package com.blaise.practice.model;

/** 题型。label 用于界面显示和 Excel 导入时识别“题型”列。 */
public enum QuestionType {
    SINGLE("单选"),
    MULTIPLE("多选"),
    JUDGE("判断"),
    BLANK("填空"),
    SHORT("简答");

    private final String label;

    QuestionType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 单选、多选需要选项。 */
    public boolean isChoice() {
        return this == SINGLE || this == MULTIPLE;
    }

    /** 简答题以外都能自动判分。 */
    public boolean isObjective() {
        return this != SHORT;
    }

    /** 按中文名（“单选”“单选题”）或英文名识别，认不出返回 null。 */
    public static QuestionType parse(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String s = text.trim();
        for (QuestionType t : values()) {
            if (t.name().equalsIgnoreCase(s) || t.label.equals(s) || (t.label + "题").equals(s)) {
                return t;
            }
        }
        return null;
    }
}
