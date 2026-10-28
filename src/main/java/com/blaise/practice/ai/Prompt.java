package com.blaise.practice.ai;

import java.util.Map;

/**
 * 填好变量的一次提示词。vars 一并带上，{@link MockAiClient} 按它造假数据。
 *
 * @param name   模板名，例如 grade_short_v1（同时是日志里的 prompt_version）
 * @param system system 消息
 * @param user   user 消息
 */
public record Prompt(String name, String system, String user, Map<String, String> vars) {
}
