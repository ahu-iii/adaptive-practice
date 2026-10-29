package com.blaise.practice.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * 专项练习的抽题规则（纯函数，候选题由调用方查好传进来，有单元测试）：
 * <ol>
 *     <li>学生在这个知识点上的“当前水平” = 最近一次答对的题里最高的难度（1–3），一道都没答对过算 0；</li>
 *     <li>目标难度 = 当前水平 + 1，最高 3；</li>
 *     <li>先按层排：没做过的题 → 以前错过的题（在错题本里，含已掌握）→ 其余做过的题；</li>
 *     <li>同一层里难度等于目标的排前面，其次按和目标差几级，差得一样的随机；</li>
 *     <li>按这个顺序取前 size 道；候选题不够就有几道取几道（开始前页面会提示只有几道）。</li>
 * </ol>
 * 例：水平 1（答对过难度 1 的题，难度 2、3 的都没答对过）→ 目标难度 2；
 * 没做过的题有难度 1、2、3 各一道 → 先出难度 2 的，再出 1 和 3（随机先后），然后才轮到错过的题。
 */
public final class DrillPicker {

    public static final int MAX_DIFFICULTY = 3;

    private DrillPicker() {
    }

    /** 这名学生和一道题的关系。 */
    public enum History {
        /** 从没作答过（练习、复习、专项练习都没有） */
        NEW,
        /** 以前错过：在错题本里，不管现在是复习中还是已掌握 */
        WRONG,
        /** 作答过，但从没进过错题本 */
        DONE
    }

    /**
     * 一道候选题。
     *
     * @param latestCorrect 最近一次作答是否答对；没作答过为 false
     */
    public record Candidate(long questionId, int difficulty, History history, boolean latestCorrect) {
    }

    /** 当前水平：最近一次答对的题里最高的难度，没有就是 0。 */
    public static int level(List<Candidate> candidates) {
        return candidates.stream()
                .filter(c -> c.history() != History.NEW && c.latestCorrect())
                .mapToInt(Candidate::difficulty)
                .max()
                .orElse(0);
    }

    public static int target(int level) {
        return Math.min(level + 1, MAX_DIFFICULTY);
    }

    /** 按规则排好序取前 size 道，返回题目 id。 */
    public static List<Long> pick(List<Candidate> candidates, int size, Random random) {
        int target = target(level(candidates));
        List<Candidate> shuffled = new ArrayList<>(candidates);
        // 先打乱再做稳定排序：排序键相同的题之间是随机顺序
        Collections.shuffle(shuffled, random);
        // 和目标差 0 级（正好是目标难度）的自然排最前
        shuffled.sort(Comparator.comparingInt((Candidate c) -> c.history().ordinal())
                .thenComparingInt(c -> Math.abs(c.difficulty() - target)));
        return shuffled.stream().limit(Math.max(size, 0)).map(Candidate::questionId).toList();
    }
}
