package com.blaise.practice.model;

import java.time.LocalDateTime;

/** 课程。teacherName 和各项计数是列表页联表查出来的，不是表字段。 */
public class Course {

    private Long id;
    private String name;
    private String description;
    private Long teacherId;
    private LocalDateTime createdAt;

    private String teacherName;
    private int kpCount;
    private int questionCount;
    private int studentCount;

    /** 学生端“我的课程”：这门课里我能看到的练习数、现在可以作答的练习数。 */
    private int practiceCount;
    private int openPracticeCount;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Long getTeacherId() {
        return teacherId;
    }

    public void setTeacherId(Long teacherId) {
        this.teacherId = teacherId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getTeacherName() {
        return teacherName;
    }

    public void setTeacherName(String teacherName) {
        this.teacherName = teacherName;
    }

    public int getKpCount() {
        return kpCount;
    }

    public void setKpCount(int kpCount) {
        this.kpCount = kpCount;
    }

    public int getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(int questionCount) {
        this.questionCount = questionCount;
    }

    public int getStudentCount() {
        return studentCount;
    }

    public void setStudentCount(int studentCount) {
        this.studentCount = studentCount;
    }

    public int getPracticeCount() {
        return practiceCount;
    }

    public void setPracticeCount(int practiceCount) {
        this.practiceCount = practiceCount;
    }

    public int getOpenPracticeCount() {
        return openPracticeCount;
    }

    public void setOpenPracticeCount(int openPracticeCount) {
        this.openPracticeCount = openPracticeCount;
    }
}
