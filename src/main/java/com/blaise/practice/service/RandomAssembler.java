package com.blaise.practice.service;

import com.blaise.practice.model.RandomQuota;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * 随机组卷的抽题规则（纯函数，候选题由调用方查好传进来）：
 * <ul>
 *     <li>每条配额从自己的候选题里随机抽 count 道，同一道题不会被两条配额同时抽到；</li>
 *     <li>配额之间可能重叠（例如“Servlet 基础”和它的子知识点“Servlet 生命周期”），
 *         候选题少的配额先抽，尽量不让宽泛的配额把窄配额要的题抢走；</li>
 *     <li>任何一条配额题量不够，就整体不抽，返回每条缺几道（spec §4：明确提示缺几道，不能悄悄少出）。</li>
 * </ul>
 */
public final class RandomAssembler {

    private RandomAssembler() {
    }

    /** 抽题结果。shortfalls 为空才算成功，此时 picked 按配额顺序排列。 */
    public static final class Result {
        private final List<Long> picked;
        private final List<String> shortfalls;

        Result(List<Long> picked, List<String> shortfalls) {
            this.picked = picked;
            this.shortfalls = shortfalls;
        }

        public List<Long> getPicked() {
            return picked;
        }

        public List<String> getShortfalls() {
            return shortfalls;
        }

        public boolean isOk() {
            return shortfalls.isEmpty();
        }
    }

    /**
     * @param quotas 配额
     * @param pools  每条配额对应的候选题 id（与 quotas 一一对应，已经排除了试卷里已有的题）
     */
    public static Result pick(List<RandomQuota> quotas, List<List<Long>> pools, Random random) {
        if (quotas.size() != pools.size()) {
            throw new IllegalArgumentException("配额和候选题的数量不一致");
        }
        List<Integer> order = IntStream.range(0, quotas.size()).boxed()
                .sorted(Comparator.comparingInt((Integer i) -> pools.get(i).size()).thenComparingInt(i -> i))
                .toList();

        Set<Long> used = new HashSet<>();
        List<List<Long>> chosen = new ArrayList<>(Collections.nCopies(quotas.size(), List.of()));
        String[] shortfallByIndex = new String[quotas.size()];
        for (int i : order) {
            RandomQuota quota = quotas.get(i);
            List<Long> available = new ArrayList<>();
            for (Long id : pools.get(i)) {
                if (!used.contains(id)) {
                    available.add(id);
                }
            }
            int need = quota.getCount();
            if (available.size() < need) {
                int missing = need - available.size();
                shortfallByIndex[i] = pools.get(i).size() >= need
                        ? quota.getLabel() + "：要 " + need + " 道，可抽的题有一部分已被其他配额抽走，还缺 " + missing + " 道"
                        : quota.getLabel() + "：要 " + need + " 道，只有 " + available.size() + " 道可抽，还缺 " + missing + " 道";
                continue;
            }
            Collections.shuffle(available, random);
            List<Long> take = available.subList(0, need);
            used.addAll(take);
            chosen.set(i, List.copyOf(take));
        }

        List<String> shortfalls = new ArrayList<>();
        for (String s : shortfallByIndex) {
            if (s != null) {
                shortfalls.add(s);
            }
        }
        if (!shortfalls.isEmpty()) {
            return new Result(List.of(), shortfalls);
        }
        List<Long> picked = new ArrayList<>();
        chosen.forEach(picked::addAll);
        return new Result(picked, List.of());
    }
}
