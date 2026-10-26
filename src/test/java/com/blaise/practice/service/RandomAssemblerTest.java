package com.blaise.practice.service;

import com.blaise.practice.model.QuestionType;
import com.blaise.practice.model.RandomQuota;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RandomAssemblerTest {

    private static RandomQuota quota(String kpName, int count) {
        RandomQuota q = new RandomQuota(1L, null, null, count);
        q.setKpName(kpName);
        return q;
    }

    @Test
    void picksRequestedCountFromEachPoolInQuotaOrder() {
        List<RandomQuota> quotas = List.of(quota("Servlet", 2), quota("JDBC", 1));
        List<List<Long>> pools = List.of(List.of(1L, 2L, 3L), List.of(10L, 11L));

        RandomAssembler.Result r = RandomAssembler.pick(quotas, pools, new Random(42));

        assertTrue(r.isOk());
        assertEquals(3, r.getPicked().size());
        assertTrue(List.of(1L, 2L, 3L).containsAll(r.getPicked().subList(0, 2)));
        assertTrue(List.of(10L, 11L).contains(r.getPicked().get(2)));
    }

    @Test
    void neverPicksTheSameQuestionTwiceAcrossOverlappingQuotas() {
        // “Servlet 基础”包括子知识点“生命周期”，两条配额的候选题重叠
        List<RandomQuota> quotas = List.of(quota("Servlet 基础", 3), quota("Servlet 生命周期", 2));
        List<List<Long>> pools = List.of(List.of(1L, 2L, 3L, 4L, 5L), List.of(1L, 2L));

        for (int seed = 0; seed < 50; seed++) {
            RandomAssembler.Result r = RandomAssembler.pick(quotas, pools, new Random(seed));
            assertTrue(r.isOk(), "seed " + seed);
            assertEquals(5, new HashSet<>(r.getPicked()).size());
            // 窄配额先抽，宽配额不会把它要的 1、2 抢走
            assertEquals(List.of(1L, 2L), r.getPicked().subList(3, 5).stream().sorted().toList());
        }
    }

    @Test
    void reportsHowManyAreMissingAndPicksNothing() {
        RandomQuota hard = new RandomQuota(1L, QuestionType.SINGLE, 3, 4);
        hard.setKpName("Servlet 生命周期");
        List<RandomQuota> quotas = List.of(quota("JDBC", 1), hard);
        List<List<Long>> pools = List.of(List.of(10L), List.of(1L));

        RandomAssembler.Result r = RandomAssembler.pick(quotas, pools, new Random(1));

        assertFalse(r.isOk());
        assertTrue(r.getPicked().isEmpty());
        assertEquals(List.of("Servlet 生命周期 / 单选 / 难：要 4 道，只有 1 道可抽，还缺 3 道"), r.getShortfalls());
    }

    @Test
    void explainsWhenOverlapCausesTheShortfall() {
        List<RandomQuota> quotas = List.of(quota("A", 2), quota("B", 2));
        List<List<Long>> pools = List.of(List.of(1L, 2L), List.of(1L, 2L));

        RandomAssembler.Result r = RandomAssembler.pick(quotas, pools, new Random(1));

        assertFalse(r.isOk());
        assertEquals(1, r.getShortfalls().size());
        assertTrue(r.getShortfalls().get(0).contains("已被其他配额抽走，还缺 2 道"));
    }

    @Test
    void sameSeedGivesSameResult() {
        List<RandomQuota> quotas = List.of(quota("A", 3));
        List<List<Long>> pools = List.of(List.of(1L, 2L, 3L, 4L, 5L, 6L));
        assertEquals(RandomAssembler.pick(quotas, pools, new Random(7)).getPicked(),
                RandomAssembler.pick(quotas, pools, new Random(7)).getPicked());
    }
}
