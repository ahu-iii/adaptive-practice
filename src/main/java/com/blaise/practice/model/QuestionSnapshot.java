package com.blaise.practice.model;

import com.blaise.practice.util.JsonUtil;
import com.blaise.practice.util.Scores;

import java.math.BigDecimal;
import java.util.List;

/**
 * 试卷快照（spec §3.1）：发布练习时把题目当时的题干、选项、答案、解析和分值复制一份，
 * 存进 practice_question.snapshot_json。之后教师再改题、停用题，已发布练习的作答、判分和历史成绩都只看快照。
 * <p>
 * 草稿阶段还没有快照，页面上用 {@link #of} 从题库里的当前题目临时生成一份来显示，两种情况共用同一套 JSP。
 */
public class QuestionSnapshot {

    private Long questionId;
    private QuestionType type;
    private String stem;
    private List<QuestionOption> options;
    private String answer;
    private String analysis;
    private BigDecimal score;
    private Long kpId;
    private String kpName;
    private int difficulty;

    public static QuestionSnapshot of(Question q, BigDecimal score) {
        QuestionSnapshot s = new QuestionSnapshot();
        s.questionId = q.getId();
        s.type = q.getType();
        s.stem = q.getStem();
        s.options = q.getType().isChoice() ? q.getOptions() : List.of();
        s.answer = q.getAnswer();
        s.analysis = q.getAnalysis();
        s.score = score;
        s.kpId = q.getKpId();
        s.kpName = q.getKpName();
        s.difficulty = q.getDifficulty();
        return s;
    }

    public String toJson() {
        return JsonUtil.toJson(this);
    }

    public static QuestionSnapshot fromJson(String json) {
        QuestionSnapshot s = JsonUtil.fromJson(json, QuestionSnapshot.class);
        if (s.options == null) {
            s.options = List.of();
        }
        return s;
    }

    // ---------- 给 JSP 用的派生字段（和 Question 的显示规则一致） ----------

    public String getAnswerText() {
        return asQuestion().getAnswerText();
    }

    public String getDifficultyLabel() {
        return asQuestion().getDifficultyLabel();
    }

    public String getScoreText() {
        return Scores.format(score);
    }

    private Question asQuestion() {
        Question q = new Question();
        q.setType(type);
        q.setAnswer(answer);
        q.setDifficulty(difficulty);
        return q;
    }

    // ---------- getter ----------

    public Long getQuestionId() {
        return questionId;
    }

    public QuestionType getType() {
        return type;
    }

    public String getStem() {
        return stem;
    }

    public List<QuestionOption> getOptions() {
        return options;
    }

    public String getAnswer() {
        return answer;
    }

    public String getAnalysis() {
        return analysis;
    }

    public BigDecimal getScore() {
        return score;
    }

    public Long getKpId() {
        return kpId;
    }

    public String getKpName() {
        return kpName;
    }

    public int getDifficulty() {
        return difficulty;
    }
}
