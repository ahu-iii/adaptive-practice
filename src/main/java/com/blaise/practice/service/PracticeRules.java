package com.blaise.practice.service;

import com.blaise.practice.model.QuestionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.Map;

/** 组卷和发布的校验规则（纯函数，便于单元测试）。 */
public final class PracticeRules {

    public static final int MAX_TITLE = 200;
    /** 一条随机配额最多抽几道、一份试卷最多几道题。 */
    public static final int MAX_QUOTA_COUNT = 50;
    public static final int MAX_QUESTIONS = 100;

    /** 加题时的默认分值，教师可以在试卷里逐题修改。 */
    public static final Map<QuestionType, BigDecimal> DEFAULT_SCORES = defaultScores();

    private PracticeRules() {
    }

    private static Map<QuestionType, BigDecimal> defaultScores() {
        Map<QuestionType, BigDecimal> m = new EnumMap<>(QuestionType.class);
        m.put(QuestionType.SINGLE, new BigDecimal("2.0"));
        m.put(QuestionType.MULTIPLE, new BigDecimal("4.0"));
        m.put(QuestionType.JUDGE, new BigDecimal("2.0"));
        m.put(QuestionType.BLANK, new BigDecimal("4.0"));
        m.put(QuestionType.SHORT, new BigDecimal("10.0"));
        return Map.copyOf(m);
    }

    /** 标题：必填，不超过 200 字。合格返回 null，否则返回提示。 */
    public static String checkTitle(String title) {
        if (title == null || title.isBlank()) {
            return "请填写练习标题";
        }
        if (title.length() > MAX_TITLE) {
            return "标题不能超过 " + MAX_TITLE + " 字";
        }
        return null;
    }

    /**
     * 作答时间段。保存草稿时只要求截止晚于开始；发布时（publishing = true）还要求截止时间晚于现在（spec §3.2）。
     * 开始时间可以早于现在，表示发布后立即可以作答。合格返回 null，否则返回提示。
     */
    public static String checkTimes(LocalDateTime startAt, LocalDateTime endAt, LocalDateTime now, boolean publishing) {
        if (startAt == null) {
            return "请填写开始时间";
        }
        if (endAt == null) {
            return "请填写截止时间";
        }
        if (!endAt.isAfter(startAt)) {
            return "截止时间必须晚于开始时间";
        }
        if (publishing && !endAt.isAfter(now)) {
            return "截止时间必须晚于现在，请重新选择后再发布";
        }
        return null;
    }
}
