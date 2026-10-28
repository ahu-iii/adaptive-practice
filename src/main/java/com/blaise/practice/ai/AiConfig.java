package com.blaise.practice.ai;

import com.blaise.practice.model.Role;
import com.blaise.practice.util.Env;

/**
 * AI 相关配置（spec §5、§7），都从 {@link Env} 读，密钥只放环境变量或本地 app.properties。
 * <ul>
 *     <li>AI_ENABLED=false：AI 入口全部隐藏，交卷、复核、错题本照常；</li>
 *     <li>AI_MOCK=true：用 {@link MockAiClient} 返回固定格式的假数据，开发和答辩兜底用；</li>
 *     <li>LLM_BASE_URL / LLM_MODEL / LLM_API_KEY：OpenAI 兼容接口，换这三项就能在智谱、DeepSeek 之间切换。</li>
 * </ul>
 */
public final class AiConfig {

    private AiConfig() {
    }

    public static boolean enabled() {
        return Env.getBoolean("AI_ENABLED", false);
    }

    public static boolean mock() {
        return Env.getBoolean("AI_MOCK", true);
    }

    public static String baseUrl() {
        return Env.get("LLM_BASE_URL", "https://api.deepseek.com");
    }

    public static String model() {
        return mock() ? "mock" : Env.get("LLM_MODEL", "deepseek-flash");
    }

    public static String apiKey() {
        return Env.get("LLM_API_KEY");
    }

    /** 模型支持 response_format=json_object 时打开；不支持的模型设为 false，回复里截取第一个 JSON。 */
    public static boolean jsonMode() {
        return Env.getBoolean("LLM_JSON_MODE", true);
    }

    public static int timeoutSeconds() {
        return Env.getInt("LLM_TIMEOUT_SECONDS", 60);
    }

    /** AI 任务线程池大小：同时最多几个调用在路上，免得把模型接口的并发限制打满。 */
    public static int threads() {
        return Env.getInt("AI_THREADS", 2);
    }

    /** 错题收录后自动做错因分析；关掉后只有学生点“分析错因”才调用。 */
    public static boolean autoAnalyze() {
        return Env.getBoolean("AI_AUTO_ANALYZE", true);
    }

    /** 每人每天的 AI 调用次数（spec §5 额度），从 ai_call_log 计数。系统自动触发的调用不算在个人头上。 */
    public static int dailyQuota(Role role) {
        return switch (role) {
            case STUDENT -> Env.getInt("AI_QUOTA_STUDENT", 30);
            case TEACHER -> Env.getInt("AI_QUOTA_TEACHER", 100);
            case ADMIN -> Env.getInt("AI_QUOTA_ADMIN", 100);
        };
    }
}
