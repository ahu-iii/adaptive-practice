package com.blaise.practice.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 一轮专项练习的进度，放在 HttpSession 里（同时只有一轮，重新开始会替换掉旧的）。
 * 抽到的题按顺序一题一题做；每题的结果另外写进 drill_record，这里只记顺序和对错，用来出本轮小结。
 * 两个标签页同时提交时由 {@code DrillService} 对这个对象加锁，同一题只算一次。
 */
public class DrillSession implements Serializable {

    private static final long serialVersionUID = 1L;

    private final long courseId;
    private final String courseName;
    private final long kpId;
    private final String kpName;
    private final List<Long> questionIds;
    /** 与 questionIds 一一对应：true 答对、false 答错、null 还没做或被跳过。 */
    private final List<Boolean> results;
    private int index;
    private int skipped;

    public DrillSession(long courseId, String courseName, long kpId, String kpName, List<Long> questionIds) {
        this.courseId = courseId;
        this.courseName = courseName;
        this.kpId = kpId;
        this.kpName = kpName;
        this.questionIds = List.copyOf(questionIds);
        this.results = new ArrayList<>(Collections.nCopies(questionIds.size(), null));
    }

    /** 当前要做的题；做完了为 null。 */
    public Long getCurrentQuestionId() {
        return isFinished() ? null : questionIds.get(index);
    }

    public void record(boolean correct) {
        results.set(index, correct);
        index++;
    }

    /** 这道题开练后被放进了还没截止的练习（或被停用），跳过不做。 */
    public void skip() {
        skipped++;
        index++;
    }

    public boolean isFinished() {
        return index >= questionIds.size();
    }

    public long getCourseId() {
        return courseId;
    }

    public String getCourseName() {
        return courseName;
    }

    public long getKpId() {
        return kpId;
    }

    public String getKpName() {
        return kpName;
    }

    public List<Long> getQuestionIds() {
        return questionIds;
    }

    public List<Boolean> getResults() {
        return Collections.unmodifiableList(results);
    }

    public int getTotal() {
        return questionIds.size();
    }

    /** 第几题（从 1 开始）。 */
    public int getPosition() {
        return Math.min(index + 1, questionIds.size());
    }

    public int getAnswered() {
        return (int) results.stream().filter(r -> r != null).count();
    }

    public int getCorrect() {
        return (int) results.stream().filter(Boolean.TRUE::equals).count();
    }

    public int getSkipped() {
        return skipped;
    }
}
