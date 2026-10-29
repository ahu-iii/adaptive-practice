package com.blaise.practice.service;

import com.blaise.practice.service.DrillPicker.Candidate;
import com.blaise.practice.service.DrillPicker.History;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DrillPickerTest {

    private static Candidate fresh(long id, int difficulty) {
        return new Candidate(id, difficulty, History.NEW, false);
    }

    private static Candidate wrong(long id, int difficulty, boolean latestCorrect) {
        return new Candidate(id, difficulty, History.WRONG, latestCorrect);
    }

    private static Candidate done(long id, int difficulty) {
        return new Candidate(id, difficulty, History.DONE, true);
    }

    @Test
    void levelIsHighestDifficultyAnsweredCorrectlyLastTime() {
        assertEquals(0, DrillPicker.level(List.of(fresh(1, 3), wrong(2, 2, false))), "一道都没答对过");
        assertEquals(2, DrillPicker.level(List.of(done(1, 1), wrong(2, 2, true), wrong(3, 3, false))));
        assertEquals(3, DrillPicker.level(List.of(done(1, 3))));
    }

    @Test
    void neverAnsweredQuestionsDoNotCountTowardsLevel() {
        // latestCorrect 对 NEW 没有意义，即使传了 true 也不算
        assertEquals(0, DrillPicker.level(List.of(new Candidate(1, 3, History.NEW, true))));
    }

    @Test
    void targetIsOneAboveLevelCappedAtThree() {
        assertEquals(1, DrillPicker.target(0));
        assertEquals(2, DrillPicker.target(1));
        assertEquals(3, DrillPicker.target(2));
        assertEquals(3, DrillPicker.target(3));
    }

    @Test
    void tiersComeFirstNewThenWrongThenDone() {
        List<Candidate> cs = List.of(done(1, 1), wrong(2, 1, false), fresh(3, 1));
        assertEquals(List.of(3L, 2L, 1L), DrillPicker.pick(cs, 5, new Random(1)));
    }

    @Test
    void targetDifficultyFirstWithinATier() {
        // 水平 1（题 9 答对过，难度 1）→ 目标 2
        List<Candidate> cs = List.of(done(9, 1), fresh(1, 1), fresh(2, 3), fresh(3, 2));
        List<Long> picked = DrillPicker.pick(cs, 4, new Random(7));
        assertEquals(3L, picked.get(0), "没做过的题里难度 2 的先出");
        assertEquals(Set.of(1L, 2L), new HashSet<>(picked.subList(1, 3)), "难度 1 和 3 离目标一样远");
        assertEquals(9L, picked.get(3), "做过的题排最后");
    }

    @Test
    void tierBeatsDifficulty() {
        // 目标难度 1；错过的题难度正好是 1，但没做过的题哪怕难度 3 也排在它前面
        List<Candidate> cs = List.of(wrong(1, 1, false), fresh(2, 3));
        assertEquals(List.of(2L, 1L), DrillPicker.pick(cs, 2, new Random(3)));
    }

    @Test
    void closerDifficultyBeforeFartherOne() {
        // 水平 0 → 目标 1：难度 2 比难度 3 先出
        List<Candidate> cs = List.of(fresh(1, 3), fresh(2, 2));
        assertEquals(List.of(2L, 1L), DrillPicker.pick(cs, 2, new Random(5)));
    }

    @Test
    void takesAtMostSizeAndAsManyAsAvailable() {
        List<Candidate> cs = List.of(fresh(1, 1), fresh(2, 1), fresh(3, 1));
        assertEquals(2, DrillPicker.pick(cs, 2, new Random(1)).size());
        assertEquals(3, DrillPicker.pick(cs, 5, new Random(1)).size(), "不够 5 道就有几道出几道");
        assertTrue(DrillPicker.pick(List.of(), 5, new Random(1)).isEmpty());
    }

    @RepeatedTest(20)
    void tiesAreRandomButNeverDuplicated() {
        List<Candidate> cs = List.of(fresh(1, 1), fresh(2, 1), fresh(3, 1), fresh(4, 1));
        List<Long> picked = DrillPicker.pick(cs, 4, new Random());
        assertEquals(4, new HashSet<>(picked).size());
    }
}
