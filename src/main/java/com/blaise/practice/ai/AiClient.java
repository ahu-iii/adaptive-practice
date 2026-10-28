package com.blaise.practice.ai;

/**
 * 大模型调用（spec §5 调用链）：{@link OpenAiCompatibleClient} 走真实接口，{@link MockAiClient} 返回假数据，
 * 由 AI_MOCK 决定用哪个（{@link #create()}）。实现只负责一问一答，日志、额度、重试在 {@code AiService}。
 */
public interface AiClient {

    AiReply chat(Prompt prompt) throws AiException;

    static AiClient create() {
        return AiConfig.mock() ? new MockAiClient() : new OpenAiCompatibleClient();
    }
}
