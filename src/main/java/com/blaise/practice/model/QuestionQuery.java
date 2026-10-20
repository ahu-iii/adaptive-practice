package com.blaise.practice.model;

/** 题库列表的筛选条件。为空的条件不参与筛选。 */
public class QuestionQuery {

    public static final int PAGE_SIZE = 20;

    private Long courseId;
    /** 选的是一级知识点时，连同它的子知识点一起筛。 */
    private Long kpId;
    private QuestionType type;
    private Integer difficulty;
    private QuestionStatus status;
    private String keyword;
    private int page = 1;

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

    public Integer getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Integer difficulty) {
        this.difficulty = difficulty;
    }

    public QuestionStatus getStatus() {
        return status;
    }

    public void setStatus(QuestionStatus status) {
        this.status = status;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = Math.max(1, page);
    }

    public boolean isFiltered() {
        return kpId != null || type != null || difficulty != null || status != null
                || (keyword != null && !keyword.isBlank());
    }
}
