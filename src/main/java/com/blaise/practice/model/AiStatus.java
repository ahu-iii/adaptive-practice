package com.blaise.practice.model;

/**
 * 异步 AI 任务的状态（answer_record.ai_status、wrong_item.ai_status）：
 * 没有任务 → 排队中 → 已完成 / 失败。定时任务把排队中的重新入队，应用重启也不会丢。
 */
public enum AiStatus {
    NONE,
    PENDING,
    DONE,
    FAILED
}
