package com.blaise.practice.ai;

/**
 * AI 功能，对应 ai_call_log.feature。prompt 是 resources/prompts/ 下的模板名（带版本号），
 * 日志里记录用的是哪个版本，方便对比调优效果（spec §5 Prompt 管理）。
 */
public enum AiFeature {
    GEN_QUESTION("AI 出题", "gen_question_v2"),
    GRADE_SHORT("简答题判分建议", "grade_short_v1"),
    ANALYZE_WRONG("错因分析", "analyze_wrong_v1");

    private final String label;
    private final String prompt;

    AiFeature(String label, String prompt) {
        this.label = label;
        this.prompt = prompt;
    }

    public String getLabel() {
        return label;
    }

    public String getPrompt() {
        return prompt;
    }

    /** 日志里的 feature 可能有以后才加的值，认不出返回 null。 */
    public static AiFeature parse(String name) {
        for (AiFeature f : values()) {
            if (f.name().equals(name)) {
                return f;
            }
        }
        return null;
    }
}
