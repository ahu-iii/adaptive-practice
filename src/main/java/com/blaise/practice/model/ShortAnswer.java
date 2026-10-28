package com.blaise.practice.model;

import com.blaise.practice.util.JsonUtil;
import com.blaise.practice.util.Scores;
import com.google.gson.JsonParseException;

import java.math.BigDecimal;
import java.util.List;

/**
 * 复核页上的一份简答题答案（answer_record），带学生姓名和 AI 建议。
 * ai_comment 存的是 JSON：{"hit_points": [...], "missing_points": [...], "comment": "..."}，这里解析出来给页面用。
 */
public class ShortAnswer {

    private Long id;
    private Long questionId;
    private String answer;
    private AiStatus aiStatus;
    private BigDecimal aiScore;
    private String aiCommentJson;
    private BigDecimal finalScore;
    private boolean reviewed;
    private SubmissionStatus submissionStatus;
    private String studentName;
    private String studentUsername;

    private AiComment parsed;

    /** 还能改分：整份答卷还在待复核。全部复核完、答卷已出分后就定下来了。 */
    public boolean isEditable() {
        return submissionStatus == SubmissionStatus.PENDING_REVIEW;
    }

    public String getAiScoreText() {
        return Scores.format(aiScore);
    }

    public String getFinalScoreText() {
        return Scores.format(finalScore);
    }

    public List<String> getHitPoints() {
        return comment().hit_points == null ? List.of() : comment().hit_points;
    }

    public List<String> getMissingPoints() {
        return comment().missing_points == null ? List.of() : comment().missing_points;
    }

    public String getAiComment() {
        return comment().comment == null ? "" : comment().comment;
    }

    private AiComment comment() {
        if (parsed == null) {
            AiComment c = null;
            if (aiCommentJson != null) {
                try {
                    c = JsonUtil.fromJson(aiCommentJson, AiComment.class);
                } catch (JsonParseException e) {
                    c = null;
                }
            }
            parsed = c == null ? new AiComment() : c;
        }
        return parsed;
    }

    /** ai_comment 的存储格式，字段名和 AI 返回的一致。 */
    @SuppressWarnings("unused")
    public static class AiComment {
        List<String> hit_points;
        List<String> missing_points;
        String comment;

        public AiComment() {
        }

        public AiComment(List<String> hitPoints, List<String> missingPoints, String comment) {
            this.hit_points = hitPoints;
            this.missing_points = missingPoints;
            this.comment = comment;
        }
    }

    // ---------- getter / setter ----------

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public AiStatus getAiStatus() {
        return aiStatus;
    }

    public void setAiStatus(AiStatus aiStatus) {
        this.aiStatus = aiStatus;
    }

    public BigDecimal getAiScore() {
        return aiScore;
    }

    public void setAiScore(BigDecimal aiScore) {
        this.aiScore = aiScore;
    }

    public void setAiCommentJson(String aiCommentJson) {
        this.aiCommentJson = aiCommentJson;
        this.parsed = null;
    }

    public BigDecimal getFinalScore() {
        return finalScore;
    }

    public void setFinalScore(BigDecimal finalScore) {
        this.finalScore = finalScore;
    }

    public boolean isReviewed() {
        return reviewed;
    }

    public void setReviewed(boolean reviewed) {
        this.reviewed = reviewed;
    }

    public SubmissionStatus getSubmissionStatus() {
        return submissionStatus;
    }

    public void setSubmissionStatus(SubmissionStatus submissionStatus) {
        this.submissionStatus = submissionStatus;
    }

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public String getStudentUsername() {
        return studentUsername;
    }

    public void setStudentUsername(String studentUsername) {
        this.studentUsername = studentUsername;
    }
}
