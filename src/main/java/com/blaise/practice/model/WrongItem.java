package com.blaise.practice.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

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

    /** 清掉答案和解析（练习还没截止时）。 */
    public void redact() {
        question.setAnswer(null);
        question.setAnalysis(null);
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

    public Question getQuestion() {
        return question;
    }

    public void setQuestion(Question question) {
        this.question = question;
    }
}
