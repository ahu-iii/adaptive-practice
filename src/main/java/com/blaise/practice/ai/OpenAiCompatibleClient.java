package com.blaise.practice.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * OpenAI 兼容的 Chat Completions 接口（智谱、DeepSeek 都支持），手写 HTTP 调用，不用 LangChain4j：
 * <ol>
 *     <li>POST {LLM_BASE_URL}/chat/completions，请求头 Authorization: Bearer {LLM_API_KEY}，请求体 UTF-8 JSON；</li>
 *     <li>请求体：model、messages（system + user）、temperature，LLM_JSON_MODE 打开时加 response_format=json_object；</li>
 *     <li>响应：choices[0].message.content 是回复正文，usage.prompt_tokens / completion_tokens 记进日志。</li>
 * </ol>
 * HttpClient 是线程安全的，整个应用共用一个。
 */
public class OpenAiCompatibleClient implements AiClient {

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /** 错误信息里最多带多少字的响应体，日志字段是 VARCHAR(1000)。 */
    private static final int MAX_ERROR_BODY = 300;

    @Override
    public AiReply chat(Prompt prompt) throws AiException {
        String apiKey = AiConfig.apiKey();
        if (apiKey == null) {
            throw new AiException("没有配置 LLM_API_KEY");
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint(AiConfig.baseUrl())))
                .timeout(Duration.ofSeconds(AiConfig.timeoutSeconds()))
                .header("Content-Type", "application/json; charset=utf-8")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(requestBody(prompt).toString(), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response;
        try {
            response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            throw new AiException("请求超时（" + AiConfig.timeoutSeconds() + " 秒）", e);
        } catch (IOException e) {
            throw new AiException("网络错误：" + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiException("调用被中断（应用正在关闭）", e);
        }
        if (response.statusCode() / 100 != 2) {
            throw new AiException("接口返回 HTTP " + response.statusCode() + "：" + truncate(response.body()));
        }
        return parseResponse(response.body());
    }

    /** base URL 末尾有没有斜杠都行。 */
    static String endpoint(String baseUrl) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return base + "/chat/completions";
    }

    static JsonObject requestBody(Prompt prompt) {
        JsonArray messages = new JsonArray();
        messages.add(message("system", prompt.system()));
        messages.add(message("user", prompt.user()));
        JsonObject body = new JsonObject();
        body.addProperty("model", AiConfig.model());
        body.add("messages", messages);
        // 判分、出题都要稳定可复现，温度调低
        body.addProperty("temperature", 0.3);
        body.addProperty("stream", false);
        if (AiConfig.jsonMode()) {
            JsonObject format = new JsonObject();
            format.addProperty("type", "json_object");
            body.add("response_format", format);
        }
        return body;
    }

    static AiReply parseResponse(String body) throws AiException {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            JsonArray choices = root.getAsJsonArray("choices");
            if (choices == null || choices.isEmpty()) {
                throw new AiException("响应里没有 choices：" + truncate(body));
            }
            JsonObject message = choices.get(0).getAsJsonObject().getAsJsonObject("message");
            JsonElement content = message == null ? null : message.get("content");
            if (content == null || content.isJsonNull() || content.getAsString().isBlank()) {
                throw new AiException("模型返回了空回复");
            }
            Integer in = null;
            Integer out = null;
            JsonObject usage = root.getAsJsonObject("usage");
            if (usage != null) {
                in = intOrNull(usage, "prompt_tokens");
                out = intOrNull(usage, "completion_tokens");
            }
            return new AiReply(content.getAsString(), in, out);
        } catch (JsonParseException | IllegalStateException | ClassCastException e) {
            throw new AiException("响应不是预期的 JSON：" + truncate(body), e);
        }
    }

    private static JsonObject message(String role, String content) {
        JsonObject m = new JsonObject();
        m.addProperty("role", role);
        m.addProperty("content", content);
        return m;
    }

    private static Integer intOrNull(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() ? null : e.getAsInt();
    }

    private static String truncate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() <= MAX_ERROR_BODY ? s : s.substring(0, MAX_ERROR_BODY) + "…";
    }
}
