package com.blaise.practice.model;

import com.blaise.practice.util.JsonUtil;
import com.blaise.practice.util.QuestionCodec;
import com.blaise.practice.util.Scores;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 学生作答时看到的一道题：从试卷快照复制题干、选项、分值，<b>不含标准答案和解析</b>。
 * 截止前给学生的页面只拿到这个对象，答案在接口层就没有带出去，而不是靠 JSP 隐藏（spec §2）。
 * <p>
 * answer 是学生自己已保存的答案，格式见 {@code AnswerRules.normalize}。
 */
public class PaperQuestion {

    private int seq;
    private long questionId;
    private QuestionType type;
    private String stem;
    private List<QuestionOption> options;
    private BigDecimal score;
    /** 填空题有几个空，由标准答案的个数决定；只把个数告诉学生。 */
    private int blankCount;
    private String answer;

    public static PaperQuestion of(PracticeQuestion pq) {
        QuestionSnapshot s = pq.getContent();
        PaperQuestion q = new PaperQuestion();
        q.seq = pq.getSeq();
        q.questionId = pq.getQuestionId();
        q.type = s.getType();
        q.stem = s.getStem();
        q.options = s.getType().isChoice() ? s.getOptions() : List.of();
        q.score = pq.getScore();
        q.blankCount = s.getType() == QuestionType.BLANK ? Math.max(1, QuestionCodec.parseBlanks(s.getAnswer()).size()) : 0;
        return q;
    }

    // ---------- 给 JSP 回显已保存答案用的派生字段 ----------

    public boolean isAnswered() {
        return answer != null;
    }

    public String getScoreText() {
        return Scores.format(score);
    }

    /** 单选、多选、判断已选的选项（判断题是 T / F）。 */
    public Set<String> getChosenKeys() {
        return QuestionCodec.answerKeys(answer);
    }

    /** 填空题每个空已填的内容，个数固定为 blankCount，没填的是空串。 */
    public List<String> getBlankAnswers() {
        List<String> saved = parseBlankAnswers(answer);
        List<String> blanks = new ArrayList<>(blankCount);
        for (int i = 0; i < blankCount; i++) {
            blanks.add(i < saved.size() && saved.get(i) != null ? saved.get(i) : "");
        }
        return blanks;
    }

    /** 学生填空答案（JSON 数组）→ 每空一项；格式不对返回空列表。 */
    public static List<String> parseBlankAnswers(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<String> list = JsonUtil.gson().fromJson(json, new TypeToken<List<String>>() {
            }.getType());
            return list == null ? List.of() : list;
        } catch (JsonParseException e) {
            return List.of();
        }
    }

    // ---------- getter / setter ----------

    public int getSeq() {
        return seq;
    }

    public long getQuestionId() {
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

    public BigDecimal getScore() {
        return score;
    }

    public int getBlankCount() {
        return blankCount;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }
}
