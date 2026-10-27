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
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("MM-dd HH:mm");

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

    /** 学生端列表：当前学生的作答状态，还没开始作答为 null。 */
    private SubmissionStatus myStatus;
    private BigDecimal myObjectiveScore;
    private BigDecimal myTotalScore;

    // ---------- 派生字段 ----------

    /** 现在能不能作答：已发布，且在开始和截止时间之间（spec §3.2 的“进行中”）。 */
    public boolean openAt(LocalDateTime now) {
        return status == PracticeStatus.PUBLISHED && startAt != null && endAt != null
                && !now.isBefore(startAt) && now.isBefore(endAt);
    }

    public boolean isOpen() {
        return openAt(LocalDateTime.now());
    }

    /**
     * 已发布练习的时间阶段说明，显示在状态标签旁边，例如“未开始，10-26 12:00 开放”“进行中，11-02 18:00 截止”。
     * 状态标签本身只显示真实状态（已发布），和列表的状态筛选一致；阶段只是按当前时间推出来的提示，不单独存（spec §3.2）。
     * “已到截止时间”是定时任务还没来得及把它改成已截止。其他状态返回空串。
     */
    public String phaseHintAt(LocalDateTime now) {
        if (status != PracticeStatus.PUBLISHED || startAt == null || endAt == null) {
            return "";
        }
        if (now.isBefore(startAt)) {
            return "未开始，" + startAt.format(SHORT) + " 开放";
        }
        if (now.isBefore(endAt)) {
            return "进行中，" + endAt.format(SHORT) + " 截止";
        }
        return "已到截止时间，等待收卷";
    }

    public String getPhaseHint() {
        return phaseHintAt(LocalDateTime.now());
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

    /** 不带年份的短格式，学生端列表列数多，用它省出宽度。 */
    public String getStartAtShortText() {
        return startAt == null ? "" : startAt.format(SHORT);
    }

    public String getEndAtShortText() {
        return endAt == null ? "" : endAt.format(SHORT);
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

    /** 学生端列表“我的作答”下面的分数：已出分写总分，待复核写客观题得分。 */
    public String getMyScoreHint() {
        if (myStatus == SubmissionStatus.GRADED && myTotalScore != null) {
            return Scores.format(myTotalScore) + " / " + getTotalScoreText() + " 分";
        }
        if (myStatus == SubmissionStatus.PENDING_REVIEW && myObjectiveScore != null) {
            return "客观题 " + Scores.format(myObjectiveScore) + " 分";
        }
        return "";
    }

    /** 交过卷就能看成绩页。 */
    public boolean isMySubmitted() {
        return myStatus != null && myStatus != SubmissionStatus.IN_PROGRESS;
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

    public SubmissionStatus getMyStatus() {
        return myStatus;
    }

    public void setMyStatus(SubmissionStatus myStatus) {
        this.myStatus = myStatus;
    }

    public BigDecimal getMyObjectiveScore() {
        return myObjectiveScore;
    }

    public void setMyObjectiveScore(BigDecimal myObjectiveScore) {
        this.myObjectiveScore = myObjectiveScore;
    }

    public BigDecimal getMyTotalScore() {
        return myTotalScore;
    }

    public void setMyTotalScore(BigDecimal myTotalScore) {
        this.myTotalScore = myTotalScore;
    }
}
