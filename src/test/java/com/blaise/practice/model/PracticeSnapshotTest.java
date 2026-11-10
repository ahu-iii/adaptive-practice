package com.blaise.practice.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PracticeSnapshotTest {

    private static Question singleChoice() {
        Question q = new Question();
        q.setId(7L);
        q.setKpId(2L);
        q.setKpName("Servlet 基础 / Servlet 生命周期");
        q.setType(QuestionType.SINGLE);
        q.setStem("Servlet 的 init() 方法默认在什么时候被调用？");
        q.setOptionsJson("[{\"key\":\"A\",\"text\":\"每次请求到来时\"},{\"key\":\"B\",\"text\":\"第一次被请求时\"}]");
        q.setAnswer("B");
        q.setAnalysis("默认懒加载。");
        q.setDifficulty(1);
        return q;
    }

    @Test
    void snapshotSurvivesJsonRoundTrip() {
        QuestionSnapshot s = QuestionSnapshot.fromJson(QuestionSnapshot.of(singleChoice(), new BigDecimal("2.0")).toJson());

        assertEquals(7L, s.getQuestionId());
        assertEquals(QuestionType.SINGLE, s.getType());
        assertEquals("Servlet 的 init() 方法默认在什么时候被调用？", s.getStem());
        assertEquals(2, s.getOptions().size());
        assertEquals("第一次被请求时", s.getOptions().get(1).getText());
        assertEquals("B", s.getAnswer());
        assertEquals("默认懒加载。", s.getAnalysis());
        assertEquals("2", s.getScoreText());
        assertEquals("易", s.getDifficultyLabel());
        assertEquals("Servlet 基础 / Servlet 生命周期", s.getKpName());
    }

    @Test
    void editingTheQuestionAfterwardsDoesNotChangeTheSnapshot() {
        Question q = singleChoice();
        String json = QuestionSnapshot.of(q, new BigDecimal("2.0")).toJson();

        q.setStem("改过的题干");
        q.setAnswer("A");

        QuestionSnapshot s = QuestionSnapshot.fromJson(json);
        assertEquals("Servlet 的 init() 方法默认在什么时候被调用？", s.getStem());
        assertEquals("B", s.getAnswer());
    }

    @Test
    void nonChoiceQuestionsHaveNoOptions() {
        Question q = singleChoice();
        q.setType(QuestionType.JUDGE);
        q.setAnswer("T");
        QuestionSnapshot s = QuestionSnapshot.fromJson(QuestionSnapshot.of(q, new BigDecimal("2.0")).toJson());
        assertTrue(s.getOptions().isEmpty());
        assertEquals("对", s.getAnswerText());
    }

    @Test
    void publishedPhaseIsDerivedFromTime() {
        Practice p = new Practice();
        p.setStatus(PracticeStatus.PUBLISHED);
        p.setStartAt(LocalDateTime.of(2026, 10, 26, 9, 0));
        p.setEndAt(LocalDateTime.of(2026, 10, 26, 11, 0));

        assertEquals("未开始", p.phaseHintAt(LocalDateTime.of(2026, 10, 26, 8, 59)));
        assertEquals("进行中", p.phaseHintAt(LocalDateTime.of(2026, 10, 26, 9, 0)));
        assertEquals("待收卷", p.phaseHintAt(LocalDateTime.of(2026, 10, 26, 11, 0)));

        // 学生端：已发布的直接显示阶段，过了截止时间就是已截止
        assertEquals("未开始", p.studentPhaseAt(LocalDateTime.of(2026, 10, 26, 8, 59)));
        assertEquals("进行中", p.studentPhaseAt(LocalDateTime.of(2026, 10, 26, 9, 0)));
        assertEquals("已截止", p.studentPhaseAt(LocalDateTime.of(2026, 10, 26, 11, 0)));

        // 其他状态只看状态标签，没有阶段说明
        p.setStatus(PracticeStatus.DRAFT);
        assertEquals("", p.phaseHintAt(LocalDateTime.of(2026, 10, 26, 10, 0)));
        p.setStatus(PracticeStatus.CLOSED);
        assertEquals("", p.phaseHintAt(LocalDateTime.of(2026, 10, 26, 12, 0)));
    }

    @Test
    void onlyPublishedPracticesWithoutSubmissionsCanBeWithdrawn() {
        Practice p = new Practice();
        p.setStatus(PracticeStatus.PUBLISHED);
        assertTrue(p.isWithdrawable());
        p.setStartedCount(1);
        assertFalse(p.isWithdrawable());
        p.setStartedCount(0);
        p.setStatus(PracticeStatus.CLOSED);
        assertFalse(p.isWithdrawable());
    }
}
