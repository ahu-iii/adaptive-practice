package com.blaise.practice.model;

import java.util.ArrayList;
import java.util.List;

/** 知识点，两级树：parentId 为空是一级知识点，children 只在一级知识点上有值。 */
public class KnowledgePoint {

    private Long id;
    private Long courseId;
    private Long parentId;
    private String name;
    private int sort;

    /** 直接挂在这个知识点上的题目数（不含子知识点）。 */
    private int questionCount;
    private String parentName;
    private final List<KnowledgePoint> children = new ArrayList<>();

    public boolean isTopLevel() {
        return parentId == null;
    }

    /** 下拉框和列表里显示的完整名称，例如“Servlet 基础 / Servlet 生命周期”。 */
    public String getFullName() {
        return parentName == null ? name : parentName + " / " + name;
    }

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

    public Long getParentId() {
        return parentId;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getSort() {
        return sort;
    }

    public void setSort(int sort) {
        this.sort = sort;
    }

    public int getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(int questionCount) {
        this.questionCount = questionCount;
    }

    public String getParentName() {
        return parentName;
    }

    public void setParentName(String parentName) {
        this.parentName = parentName;
    }

    public List<KnowledgePoint> getChildren() {
        return children;
    }
}
