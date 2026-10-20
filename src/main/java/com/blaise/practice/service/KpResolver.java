package com.blaise.practice.service;

import com.blaise.practice.model.KnowledgePoint;

import java.util.List;

/**
 * Excel 导入时，把“知识点”列的文字对应到知识点 id。
 * 可以只写名称（“Servlet 生命周期”），重名时要写成“一级知识点/二级知识点”。
 */
public class KpResolver {

    private final List<KnowledgePoint> points;

    /** points 需要带 parentName（二级知识点的上级名称）。 */
    public KpResolver(List<KnowledgePoint> points) {
        this.points = points;
    }

    /** 找不到或有歧义时抛 IllegalArgumentException，消息直接给教师看。 */
    public long resolve(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("没有填写知识点");
        }
        String s = text.trim();
        String[] parts = s.split("\\s*[/／]\\s*");
        List<KnowledgePoint> matches;
        if (parts.length == 2) {
            matches = points.stream()
                    .filter(kp -> parts[1].equals(kp.getName()) && parts[0].equals(kp.getParentName()))
                    .toList();
        } else {
            matches = points.stream().filter(kp -> s.equals(kp.getName())).toList();
        }
        if (matches.isEmpty()) {
            throw new IllegalArgumentException("知识点“" + s + "”在这门课里不存在，请先在“课程与知识点”里添加");
        }
        if (matches.size() > 1) {
            throw new IllegalArgumentException("有多个知识点叫“" + s + "”，请写成“一级知识点/二级知识点”");
        }
        return matches.get(0).getId();
    }
}
