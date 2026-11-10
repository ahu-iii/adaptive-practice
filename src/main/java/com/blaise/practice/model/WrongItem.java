package com.blaise.practice.model;

import com.blaise.practice.util.JsonUtil;
import com.blaise.practice.util.QuestionCodec;
import com.google.gson.JsonParseException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;

/**
 * 错题本里的一条（wrong_item），带上题库里这道题的当前内容。
 * <p>
 * locked：这道题还在某个没截止的已发布练习里。为了不让交卷早的学生把答案透露给还在作答的同学（spec §2），
 * 这时错题本不显示答案和解析（Service 调 {@link #redact()} 清掉，不靠 JSP 隐藏），今日复习也先跳过它。
 */
public class WrongItem {

    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("MM-dd");

    private Long id;
    private Long studentId;
    private Long questionId;
    private Long courseId;
    private String courseName;
    private int wrongCount;
    private WrongItemStatus status;
    private int reviewStage;
    private int correctStreak;
    private LocalDateTime nextReviewAt;
    private LocalDateTime lastWrongAt;
    private boolean locked;
    private Question question;
    private AiStatus aiStatus = AiStatus.NONE;
    private ErrorType aiErrorType;
    private String aiAnalysisJson;
    private Analysis analysis;
    private LastAnswer lastAnswer;

    /** 清掉答案和解析（练习还没截止时）。AI 错因分析里会讲正确答案，一并清掉。 */
    public void redact() {
        question.setAnswer(null);
        question.setAnalysis(null);
        aiErrorType = null;
        aiAnalysisJson = null;
        analysis = null;
    }

    /** 有可以显示的 AI 错因分析。 */
    public boolean isAiDone() {
        return aiStatus == AiStatus.DONE && aiErrorType != null && !getAiExplanation().isEmpty();
    }

    /** AI 错因分析的说明。ai_analysis 存的是 JSON：{"explanation": "...", "tip": "..."}。 */
    public String getAiExplanation() {
        return parsedAnalysis().explanation == null ? "" : parsedAnalysis().explanation;
    }

    public String getAiTip() {
        return parsedAnalysis().tip == null ? "" : parsedAnalysis().tip;
    }

    private Analysis parsedAnalysis() {
        if (analysis == null) {
            Analysis a = null;
            if (aiAnalysisJson != null) {
                try {
                    a = JsonUtil.fromJson(aiAnalysisJson, Analysis.class);
                } catch (JsonParseException e) {
                    a = null;
                }
            }
            analysis = a == null ? new Analysis() : a;
        }
        return analysis;
    }

    /** ai_analysis 的存储格式。 */
    public static class Analysis {
        String explanation;
        String tip;

        public Analysis() {
        }

        public Analysis(String explanation, String tip) {
            this.explanation = explanation;
            this.tip = tip;
        }
    }

    /**
     * 最近一次答错时的答案（错题本列表由 WrongBookService 填上）。是学生自己写的，练习没截止时也显示，
     * 只是不标对错。找不到作答记录时为 null。
     */
    public static class LastAnswer {
        private final String text;
        private final Set<String> chosenKeys;
        private final String whenText;

        public LastAnswer(String text, Set<String> chosenKeys, String whenText) {
            this.text = text;
            this.chosenKeys = chosenKeys;
            this.whenText = whenText;
        }

        /** 显示用文字；没作答为空串。 */
        public String getText() {
            return text;
        }

        /** 选了的选项（判断题是 T / F）。 */
        public Set<String> getChosenKeys() {
            return chosenKeys;
        }

        /** 没作答或点了“不会，看答案”。 */
        public boolean isBlank() {
            return text == null || text.isEmpty();
        }

        /** 什么时候答的，如“11-08 · 练习《第三章小测》”。 */
        public String getWhenText() {
            return whenText;
        }
    }

    /** 正确选项（判断题是 T / F），给选项画勾叉用；答案被清掉或不是选择 / 判断题时为空集合。 */
    public Set<String> getKeyKeys() {
        QuestionType type = question.getType();
        return type.isChoice() || type == QuestionType.JUDGE ? QuestionCodec.answerKeys(question.getAnswer()) : Set.of();
    }

    public LastAnswer getLastAnswer() {
        return lastAnswer;
    }

    public void setLastAnswer(LastAnswer lastAnswer) {
        this.lastAnswer = lastAnswer;
    }

    public boolean isReviewing() {
        return status == WrongItemStatus.REVIEWING;
    }

    /** 下次复习：今天及以前写“今天”，明天写“明天”，再往后写日期；已掌握为空串。 */
    public String getNextReviewText() {
        if (nextReviewAt == null || status != WrongItemStatus.REVIEWING) {
            return "";
        }
        LocalDate day = nextReviewAt.toLocalDate();
        LocalDate today = LocalDate.now();
        if (!day.isAfter(today)) {
            return "今天";
        }
        return day.equals(today.plusDays(1)) ? "明天" : day.format(SHORT);
    }

    public String getLastWrongText() {
        return lastWrongAt == null ? "" : lastWrongAt.format(SHORT);
    }

    // ---------- getter / setter ----------

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public Long getCourseId() {
        return courseId;
    }

    public void setCourseId(Long courseId) {
        this.courseId = courseId;
    }

    public String getCourseName() {
        return courseName;
    }

    public void setCourseName(String courseName) {
        this.courseName = courseName;
    }

    public int getWrongCount() {
        return wrongCount;
    }

    public void setWrongCount(int wrongCount) {
        this.wrongCount = wrongCount;
    }

    public WrongItemStatus getStatus() {
        return status;
    }

    public void setStatus(WrongItemStatus status) {
        this.status = status;
    }

    public int getReviewStage() {
        return reviewStage;
    }

    public void setReviewStage(int reviewStage) {
        this.reviewStage = reviewStage;
    }

    public int getCorrectStreak() {
        return correctStreak;
    }

    public void setCorrectStreak(int correctStreak) {
        this.correctStreak = correctStreak;
    }

    public LocalDateTime getNextReviewAt() {
        return nextReviewAt;
    }

    public void setNextReviewAt(LocalDateTime nextReviewAt) {
        this.nextReviewAt = nextReviewAt;
    }

    public LocalDateTime getLastWrongAt() {
        return lastWrongAt;
    }

    public void setLastWrongAt(LocalDateTime lastWrongAt) {
        this.lastWrongAt = lastWrongAt;
    }

    public boolean isLocked() {
        return locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public AiStatus getAiStatus() {
        return aiStatus;
    }

    public void setAiStatus(AiStatus aiStatus) {
        this.aiStatus = aiStatus;
    }

    public ErrorType getAiErrorType() {
        return aiErrorType;
    }

    public void setAiErrorType(ErrorType aiErrorType) {
        this.aiErrorType = aiErrorType;
    }

    public void setAiAnalysisJson(String aiAnalysisJson) {
        this.aiAnalysisJson = aiAnalysisJson;
        this.analysis = null;
    }

    public Question getQuestion() {
        return question;
    }

    public void setQuestion(Question question) {
        this.question = question;
    }
}
