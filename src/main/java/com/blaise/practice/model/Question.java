package com.blaise.practice.model;

import com.blaise.practice.util.QuestionCodec;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 题目。answer 的格式随题型变化（见 schema.sql 注释）：
 * 单选 A；多选 A,C；判断 T/F；填空 JSON 数组（每空一个数组，放可接受答案）；简答为参考答案。
 */
public class Question {

    private Long id;
    private Long courseId;
    private Long kpId;
    private QuestionType type;
    private String stem;
    private String optionsJson;
    private String answer;
    private String analysis;
    private int difficulty = 2;
    private QuestionStatus status;
    private QuestionSource source;
    private Long createdBy;
    private LocalDateTime createdAt;

    /** 列表页联表查出来的显示字段。 */
    private String courseName;
    private String kpName;

    // ---------- 给 JSP 用的派生字段 ----------

    public List<QuestionOption> getOptions() {
        return QuestionCodec.parseOptions(optionsJson);
    }

    /** 选择题的正确选项，例如 {A, C}；表单回显时勾选用。 */
    public Set<String> getAnswerKeys() {
        return QuestionCodec.answerKeys(type != null && type.isChoice() ? answer : null);
    }

    /** 填空题答案的编辑形式：每行一个空，同一空的多个答案用 | 分隔。 */
    public String getBlankLines() {
        return type == QuestionType.BLANK ? QuestionCodec.toBlankLines(answer) : "";
    }

    /** 列表和预览里显示的答案。 */
    public String getAnswerText() {
        if (type == null || answer == null) {
            return "";
        }
        return switch (type) {
            case JUDGE -> "T".equals(answer) ? "对" : "F".equals(answer) ? "错" : answer;
            case BLANK -> QuestionCodec.toBlankLines(answer).replace("\n", "；");
            default -> answer;
        };
    }

    public String getDifficultyLabel() {
        return switch (difficulty) {
            case 1 -> "易";
            case 3 -> "难";
            default -> "中";
        };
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

    public Long getKpId() {
        return kpId;
    }

    public void setKpId(Long kpId) {
        this.kpId = kpId;
    }

    public QuestionType getType() {
        return type;
    }

    public void setType(QuestionType type) {
        this.type = type;
    }

    public String getStem() {
        return stem;
    }

    public void setStem(String stem) {
        this.stem = stem;
    }

    public String getOptionsJson() {
        return optionsJson;
    }

    public void setOptionsJson(String optionsJson) {
        this.optionsJson = optionsJson;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public String getAnalysis() {
        return analysis;
    }

    public void setAnalysis(String analysis) {
        this.analysis = analysis;
    }

    public int getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(int difficulty) {
        this.difficulty = difficulty;
    }

    public QuestionStatus getStatus() {
        return status;
    }

    public void setStatus(QuestionStatus status) {
        this.status = status;
    }

    public QuestionSource getSource() {
        return source;
    }

    public void setSource(QuestionSource source) {
        this.source = source;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getCourseName() {
        return courseName;
    }

    public void setCourseName(String courseName) {
        this.courseName = courseName;
    }

    public String getKpName() {
        return kpName;
    }

    public void setKpName(String kpName) {
        this.kpName = kpName;
    }
}
