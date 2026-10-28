package com.blaise.practice.ai;

/**
 * 模型的一次回复。Token 数取自接口返回的 usage，没有时为 null。
 *
 * @param content 回复正文（期望是 JSON，由 {@link AiOutputValidator} 解析和校验）
 */
public record AiReply(String content, Integer inputTokens, Integer outputTokens) {
}
