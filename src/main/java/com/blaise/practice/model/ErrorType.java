package com.blaise.practice.model;

/** 错因（wrong_item.ai_error_type），由 AI 错因分析给出，只能是这五类之一（spec §5）。 */
public enum ErrorType {
    CONCEPT("概念不清"),
    READING("审题错误"),
    CALCULATION("计算错误"),
    MEMORY("记忆错误"),
    CARELESS("粗心");

    private final String label;

    ErrorType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 英文值（忽略大小写）或中文名都认；认不出返回 null。 */
    public static ErrorType parse(String text) {
        if (text == null) {
            return null;
        }
        String s = text.strip();
        for (ErrorType t : values()) {
            if (t.name().equalsIgnoreCase(s) || t.label.equals(s)) {
                return t;
            }
        }
        return null;
    }
}
