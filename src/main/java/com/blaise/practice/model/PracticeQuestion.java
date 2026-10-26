package com.blaise.practice.model;

import com.blaise.practice.util.Scores;

import java.math.BigDecimal;

/**
 * 试卷里的一道题：第几题、用的哪道题、分值。
 * 已发布的练习从 snapshot_json 还原题目内容；草稿还没有快照，用题库里的当前内容（见 {@link QuestionSnapshot#of}）。
 */
public class PracticeQuestion {

    private long practiceId;
    private int seq;
    private long questionId;
    private BigDecimal score;
    private QuestionSnapshot content;

    /** 草稿才有意义：题库里这道题现在的状态，停用了要提醒教师，发布时会拦下。 */
    private QuestionStatus liveStatus;

    public String getScoreText() {
        return Scores.format(score);
    }

    public boolean isUnavailable() {
        return liveStatus != null && liveStatus != QuestionStatus.ENABLED;
    }

    public long getPracticeId() {
        return practiceId;
    }

    public void setPracticeId(long practiceId) {
        this.practiceId = practiceId;
    }

    public int getSeq() {
        return seq;
    }

    public void setSeq(int seq) {
        this.seq = seq;
    }

    public long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(long questionId) {
        this.questionId = questionId;
    }

    public BigDecimal getScore() {
        return score;
    }

    public void setScore(BigDecimal score) {
        this.score = score;
    }

    public QuestionSnapshot getContent() {
        return content;
    }

    public void setContent(QuestionSnapshot content) {
        this.content = content;
    }

    public QuestionStatus getLiveStatus() {
        return liveStatus;
    }

    public void setLiveStatus(QuestionStatus liveStatus) {
        this.liveStatus = liveStatus;
    }
}
