package com.blaise.practice.service;

import com.blaise.practice.model.KnowledgePoint;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KpClassifierTest {

    private static KnowledgePoint kp(long id, Long parentId, String name) {
        KnowledgePoint k = new KnowledgePoint();
        k.setId(id);
        k.setParentId(parentId);
        k.setName(name);
        return k;
    }

    private final KnowledgePoint top = kp(1, null, "集合框架");
    private final KpClassifier c = new KpClassifier(top,
            List.of(kp(11, 1L, "HashMap"), kp(12, 1L, "ArrayList 与 LinkedList"), kp(13, 1L, "迭代器")));

    @Test
    void matchesChildByName() {
        assertEquals(11, c.resolve("HashMap"));
        assertEquals(12, c.resolve("arraylist与linkedlist"), "忽略空格和大小写");
        assertEquals(13, c.resolve("集合框架 / 迭代器"), "接受“一级 / 二级”写法");
        assertEquals(13, c.resolve("集合框架／迭代器"), "全角斜杠");
        assertEquals(11, c.resolve("HashMap 的扩容机制"), "唯一包含");
    }

    @Test
    void unmatchedStaysOnChosen() {
        assertEquals(1, c.resolve(""));
        assertEquals(1, c.resolve(null));
        assertEquals(1, c.resolve("集合框架"), "模型写成一级知识点本身");
        assertEquals(1, c.resolve("泛型"), "模型编的新名称");
    }

    @Test
    void secondLevelOrLeafIgnoresModel() {
        KpClassifier leaf = new KpClassifier(kp(11, 1L, "HashMap"), List.of(kp(99, 11L, "x")));
        assertFalse(leaf.hasChoices());
        assertEquals(11, leaf.resolve("迭代器"));
        KpClassifier lonely = new KpClassifier(kp(2, null, "异常"), List.of());
        assertEquals(2, lonely.resolve("随便"));
        assertTrue(lonely.promptRule().contains("固定写 \"异常\""));
    }

    @Test
    void promptListsChildren() {
        assertTrue(c.hasChoices());
        assertTrue(c.promptRule().contains("- ArrayList 与 LinkedList"));
        assertEquals(List.of("HashMap", "ArrayList 与 LinkedList", "迭代器"), c.choiceNames());
    }
}
