package com.blaise.practice.service;

import com.blaise.practice.model.KnowledgePoint;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * AI 出题时把每道题归到知识点（纯规则，有单元测试）。
 * <p>
 * 教师选的是二级知识点（或者没有子知识点的一级知识点）：题目都挂在它上面，模型写什么都不管。
 * 教师选的是有子知识点的一级知识点：提示词里列出子知识点，让模型给每道题写上最贴切的那个（kp 字段），
 * 这里按名称对回 id——先精确匹配，再忽略空格、全半角和大小写，再接受“一级 / 二级”写法和唯一的包含关系；
 * 对不上（模型编了一个新名称、写成了一级知识点本身、没写）就留在一级知识点上，教师审核时可以再改。
 * 题库、组卷、专项练习按一级知识点筛选时都包含它的子知识点，所以留在一级上的题也不会“丢”。
 */
public final class KpClassifier {

    private final KnowledgePoint chosen;
    private final List<KnowledgePoint> children;

    /**
     * @param chosen   教师选的知识点
     * @param children 它的子知识点（选的是二级知识点时传空列表）
     */
    public KpClassifier(KnowledgePoint chosen, List<KnowledgePoint> children) {
        this.chosen = chosen;
        this.children = chosen.isTopLevel() ? List.copyOf(children) : List.of();
    }

    /** 是否需要模型给每道题选子知识点。 */
    public boolean hasChoices() {
        return !children.isEmpty();
    }

    /** 子知识点名称，按顺序。 */
    public List<String> choiceNames() {
        return children.stream().map(KnowledgePoint::getName).toList();
    }

    /** 拼进提示词的归类要求。 */
    public String promptRule() {
        if (!hasChoices()) {
            return "\"kp\" 字段固定写 \"" + chosen.getName() + "\"。";
        }
        String list = children.stream().map(c -> "   - " + c.getName()).collect(Collectors.joining("\n"));
        return "“" + chosen.getName() + "”下面分成以下子知识点：\n" + list + "\n"
                + "   每道题的 \"kp\" 字段从上面原样选一个最贴切的子知识点名称；题目尽量分散到不同的子知识点。"
                + "如果某道题综合了多个子知识点、哪个都不贴切，\"kp\" 写 \"" + chosen.getName() + "\"。";
    }

    /** 模型写的知识点名称 → 题目挂的知识点 id。 */
    public long resolve(String name) {
        if (!hasChoices() || name == null || name.isBlank()) {
            return chosen.getId();
        }
        String key = norm(name);
        // “一级 / 二级”写法：取最后一段
        String[] parts = key.split("[/>]");
        String last = parts.length == 0 ? key : parts[parts.length - 1];
        for (KnowledgePoint c : children) {
            if (c.getName().equals(name.strip())) {
                return c.getId();
            }
        }
        for (KnowledgePoint c : children) {
            String n = norm(c.getName());
            if (n.equals(key) || n.equals(last)) {
                return c.getId();
            }
        }
        // 唯一的包含关系：模型写成“HashMap 的扩容机制”而子知识点叫“HashMap”，或者反过来
        List<KnowledgePoint> contains = children.stream()
                .filter(c -> {
                    String n = norm(c.getName());
                    return n.length() >= 2 && (last.contains(n) || (last.length() >= 2 && n.contains(last)));
                })
                .toList();
        return contains.size() == 1 ? contains.get(0).getId() : chosen.getId();
    }

    /** 去空格、全角转半角（NFKC 会把“／”“＞”变成半角）、英文小写。 */
    static String norm(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFKC).replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }
}
