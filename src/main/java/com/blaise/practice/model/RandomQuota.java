package com.blaise.practice.model;

/**
 * 随机组卷的一条配额：从某个知识点（一级知识点包括它的子知识点）里，按题型、难度抽几道。
 * 题型、难度为空表示不限。用普通类而不是 record：出错回显表单时 JSP 要读字段。
 */
public class RandomQuota {

    private Long kpId;
    private QuestionType type;
    private Integer difficulty;
    private int count;

    /** 提示文字里用，例如“Servlet 基础 / 单选 / 难”。 */
    private String kpName;

    public RandomQuota() {
    }

    public RandomQuota(Long kpId, QuestionType type, Integer difficulty, int count) {
        this.kpId = kpId;
        this.type = type;
        this.difficulty = difficulty;
        this.count = count;
    }

    public String getLabel() {
        StringBuilder sb = new StringBuilder(kpName == null ? "知识点 " + kpId : kpName);
        if (type != null) {
            sb.append(" / ").append(type.getLabel());
        }
        if (difficulty != null) {
            sb.append(" / ").append(switch (difficulty) {
                case 1 -> "易";
                case 3 -> "难";
                default -> "中";
            });
        }
        return sb.toString();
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

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }

    public String getKpName() {
        return kpName;
    }

    public void setKpName(String kpName) {
        this.kpName = kpName;
    }
}
