package com.blaise.practice.model;

import com.blaise.practice.util.Scores;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** 练习（一次组好的试卷 + 作答时间段）。 */
public class Practice {

    /** 页面显示用的时间格式；datetime-local 输入框要求 yyyy-MM-ddTHH:mm。 */
    private static final DateTimeFormatter TEXT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter INPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private Long id;
    private Long courseId;
    private String title;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private PracticeStatus status;
    private Long createdBy;
    private LocalDateTime publishedAt;

    /** 列表页联表 / 子查询算出来的显示字段。 */
    private String courseName;
    private int questionCount;
    private BigDecimal totalScore = BigDecimal.ZERO;
    private int startedCount;

    // ---------- 派生字段 ----------

    /**
     * 已发布的练习按当前时间细分为“未开始 / 进行中 / 已到截止时间”（最后一种是定时任务还没来得及改成已截止）；
     * 其他状态直接显示状态名。
     */
    public String phaseAt(LocalDateTime now) {
        if (status != PracticeStatus.PUBLISHED || startAt == null || endAt == null) {
            return status == null ? "" : status.getLabel();
        }
        if (now.isBefore(startAt)) {
            return "未开始";
        }
        return now.isBefore(endAt) ? "进行中" : "已到截止时间";
    }

    public String getPhaseLabel() {
        return phaseAt(LocalDateTime.now());
    }

    public boolean isDraft() {
        return status == PracticeStatus.DRAFT;
    }

    /** 已有学生开始作答就不能撤回（spec §3.2）。 */
    public boolean isWithdrawable() {
        return status == PracticeStatus.PUBLISHED && startedCount == 0;
    }

    public String getStartAtText() {
        return startAt == null ? "" : startAt.format(TEXT);
    }

    public String getEndAtText() {
        return endAt == null ? "" : endAt.format(TEXT);
    }

    public String getPublishedAtText() {
        return publishedAt == null ? "" : publishedAt.format(TEXT);
    }

    public String getStartAtInput() {
        return startAt == null ? "" : startAt.format(INPUT);
    }

    public String getEndAtInput() {
        return endAt == null ? "" : endAt.format(INPUT);
    }

    /** 总分去掉多余的 0：20.0 → 20，7.5 → 7.5。 */
    public String getTotalScoreText() {
        return Scores.format(totalScore);
    }

    // ---------- getter / setter ----------

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCourseId() {
        return courseId;
    }

    public void setCourseId(Long courseId) {
        this.courseId = courseId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public LocalDateTime getStartAt() {
        return startAt;
    }

    public void setStartAt(LocalDateTime startAt) {
        this.startAt = startAt;
    }

    public LocalDateTime getEndAt() {
        return endAt;
    }

    public void setEndAt(LocalDateTime endAt) {
        this.endAt = endAt;
    }

    public PracticeStatus getStatus() {
        return status;
    }

    public void setStatus(PracticeStatus status) {
        this.status = status;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getPublishedAt() {
        return publishedAt;
    }

    public void setPublishedAt(LocalDateTime publishedAt) {
        this.publishedAt = publishedAt;
    }

    public String getCourseName() {
        return courseName;
    }

    public void setCourseName(String courseName) {
        this.courseName = courseName;
    }

    public int getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(int questionCount) {
        this.questionCount = questionCount;
    }

    public BigDecimal getTotalScore() {
        return totalScore;
    }

    public void setTotalScore(BigDecimal totalScore) {
        this.totalScore = totalScore == null ? BigDecimal.ZERO : totalScore;
    }

    public int getStartedCount() {
        return startedCount;
    }

    public void setStartedCount(int startedCount) {
        this.startedCount = startedCount;
    }
}
