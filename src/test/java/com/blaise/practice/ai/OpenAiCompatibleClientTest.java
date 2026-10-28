package com.blaise.practice.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OpenAiCompatibleClientTest {

    @Test
    void endpointToleratesTrailingSlash() {
        assertEquals("https://api.deepseek.com/chat/completions", OpenAiCompatibleClient.endpoint("https://api.deepseek.com"));
        assertEquals("https://open.bigmodel.cn/api/paas/v4/chat/completions",
                OpenAiCompatibleClient.endpoint("https://open.bigmodel.cn/api/paas/v4/"));
    }

    @Test
    void parsesContentAndUsage() throws AiException {
        AiReply r = OpenAiCompatibleClient.parseResponse("""
                {"id": "x", "choices": [{"index": 0, "message": {"role": "assistant", "content": "{\\"score\\": 3}"}}],
                 "usage": {"prompt_tokens": 120, "completion_tokens": 30, "total_tokens": 150}}
                """);
        assertEquals("{\"score\": 3}", r.content());
        assertEquals(120, r.inputTokens());
        assertEquals(30, r.outputTokens());

        AiReply noUsage = OpenAiCompatibleClient.parseResponse("{\"choices\": [{\"message\": {\"content\": \"hi\"}}]}");
        assertNull(noUsage.inputTokens());
    }

    @Test
    void rejectsEmptyOrMalformedResponses() {
        assertThrows(AiException.class, () -> OpenAiCompatibleClient.parseResponse("{\"choices\": []}"));
        assertThrows(AiException.class, () -> OpenAiCompatibleClient.parseResponse("{\"choices\": [{\"message\": {\"content\": \"\"}}]}"));
        assertThrows(AiException.class, () -> OpenAiCompatibleClient.parseResponse("<html>502 Bad Gateway</html>"));
    }
}
