package com.blaise.practice.service;

import com.blaise.practice.ai.AiClient;
import com.blaise.practice.ai.AiConfig;
import com.blaise.practice.ai.AiException;
import com.blaise.practice.ai.AiFeature;
import com.blaise.practice.ai.AiReply;
import com.blaise.practice.ai.Prompt;
import com.blaise.practice.ai.PromptLoader;
import com.blaise.practice.dao.AiCallLogDao;
import com.blaise.practice.model.LoginUser;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 所有 AI 调用的唯一入口（spec §5）：填提示词 → 调模型 → 写 ai_call_log（功能、模型、prompt 版本、Token、耗时、成败）。
 * 只在 AI 任务线程池里调用（{@link AiTaskQueue}），绝不放进数据库事务，也不占 Tomcat 的请求线程。
 */
public class AiService {

    private static final Logger LOG = Logger.getLogger(AiService.class.getName());

    /** 客户端在第一次用到时按配置创建，整个应用共用一个。 */
    private static volatile AiClient client;

    private final AiCallLogDao logDao = new AiCallLogDao();

    /** 页面入口的开关检查：AI 没开时这些地址一律当作不存在。 */
    public static void requireEnabled() {
        if (!AiConfig.enabled()) {
            throw BizException.notFound("AI 功能没有开启");
        }
    }

    /** 用户主动触发的调用（出题、点“分析错因”）先查额度；系统自动触发的不查（spec §5 额度）。 */
    public void requireQuota(LoginUser user) throws SQLException {
        int quota = AiConfig.dailyQuota(user.getRole());
        int used = logDao.countSince(user.getId(), LocalDate.now().atStartOfDay());
        if (used >= quota) {
            throw new BizException(429, "今天的 AI 使用次数已经用完（每天 " + quota + " 次），明天再来吧");
        }
    }

    /** 把回复正文解析成结果；格式不对抛 {@link AiException}（{@code AiOutputValidator} 里的方法都符合）。 */
    @FunctionalInterface
    public interface Parser<T> {
        T parse(String content) throws AiException;
    }

    /**
     * 调一次模型并解析回复。每次调用写一条日志：回复内容不合格也算失败，原因写进 error_msg，便于调提示词；
     * 写日志失败只记服务器日志，不影响这次调用的结果。
     *
     * @param userId 谁触发的；系统自动触发为 null，不计入个人额度
     */
    public <T> T call(AiFeature feature, Long userId, Map<String, String> vars, Parser<T> parser) throws AiException {
        Prompt prompt = PromptLoader.load(feature.getPrompt(), vars);
        long start = System.nanoTime();
        AiReply reply = null;
        try {
            reply = client().chat(prompt);
            T result = parser.parse(reply.content());
            log(feature, userId, reply.inputTokens(), reply.outputTokens(), start, true, null);
            return result;
        } catch (AiException e) {
            String reason = reply == null ? e.getMessage() : "输出不合格：" + e.getMessage();
            log(feature, userId, reply == null ? null : reply.inputTokens(), reply == null ? null : reply.outputTokens(),
                    start, false, reason);
            throw e;
        }
    }

    // ---------- 管理员：AI 调用统计 ----------

    /** 从 from 起按功能汇总的调用次数、成败、Token、平均耗时。 */
    public List<AiCallLogDao.FeatureStat> statsSince(LocalDateTime from) throws SQLException {
        return logDao.statsByFeature(from);
    }

    public List<AiCallLogDao.UserStat> topUsersSince(LocalDateTime from) throws SQLException {
        return logDao.topUsers(from, 10);
    }

    public List<AiCallLogDao.Failure> recentFailures() throws SQLException {
        return logDao.recentFailures(20);
    }

    private void log(AiFeature feature, Long userId, Integer in, Integer out, long start, boolean ok, String error) {
        long latency = (System.nanoTime() - start) / 1_000_000;
        try {
            logDao.insert(new AiCallLogDao.Entry(userId, feature, AiConfig.model(), feature.getPrompt(), in, out,
                    latency, ok, error, LocalDateTime.now()));
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "写 AI 调用日志失败", e);
        }
    }

    private static AiClient client() {
        AiClient c = client;
        if (c == null) {
            synchronized (AiService.class) {
                if (client == null) {
                    client = AiClient.create();
                }
                c = client;
            }
        }
        return c;
    }
}
