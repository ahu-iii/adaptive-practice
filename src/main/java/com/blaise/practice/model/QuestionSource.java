package com.blaise.practice.model;

public enum QuestionSource {
    MANUAL("手工录入"),
    IMPORT("Excel 导入"),
    AI("AI 生成");

    private final String label;

    QuestionSource(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
