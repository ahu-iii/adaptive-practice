package com.blaise.practice.service;

import com.blaise.practice.ai.AiException;
import com.blaise.practice.ai.AiFeature;
import com.blaise.practice.ai.AiOutputValidator;
import com.blaise.practice.ai.PromptLoader;
import com.blaise.practice.dao.WrongItemDao;
import com.blaise.practice.model.AiStatus;
import com.blaise.practice.model.LoginUser;
import com.blaise.practice.model.Question;
import com.blaise.practice.model.WrongItem;
import com.blaise.practice.util.JsonUtil;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * AI 错因分析（M5，spec §5）：错题收录后自动分析（AI_AUTO_ANALYZE），或学生在错题本里点“分析错因”。
 * 结果缓存在 wrong_item 上，同一道错题只分析一次；失败了错题本只显示标准解析，学生可以再点一次重试。
 * 题目还在没截止的练习里时，分析会讲到正确答案，错题本不显示（{@link WrongItem#redact()}）。
 */
public class WrongAnalysisService {

    private final WrongItemDao wrongItemDao = new WrongItemDao();
    private final AiService aiService = new AiService();

    /** 学生点“分析错因”：查开关和额度，标为排队中，交给线程池；这次调用记在学生名下。 */
    public void request(long wrongItemId, LoginUser student) throws SQLException {
        AiService.requireEnabled();
        aiService.requireQuota(student);
        if (wrongItemDao.requestAnalysis(wrongItemId, student.getId()) == 0) {
            throw new BizException("这道题已经分析过或正在分析，或者不在你的错题本里");
        }
        AiTaskQueue.submit("analyze:" + wrongItemId, () -> runAnalysis(wrongItemId, student.getId()));
    }

    /**
     * 分析一道错题（在 AI 任务线程池里执行）。不是排队中直接返回；应用关闭时被中断，不改状态。
     *
     * @param userId 学生主动点的为学生 id；自动分析为 null（系统触发，不计入个人额度）
     */
    public void runAnalysis(long wrongItemId, Long userId) {
        try {
            WrongItem w = wrongItemDao.findForAnalysis(wrongItemId, LocalDateTime.now());
            if (w == null || w.getAiStatus() != AiStatus.PENDING) {
                return;
            }
            Question q = w.getQuestion();
            String answer = wrongItemDao.findLatestWrongAnswer(w.getStudentId(), w.getQuestionId());
            Map<String, String> vars = Map.of(
                    "type", q.getType().getLabel() + "题",
                    "stem", q.getStem(),
                    "options", q.getType().isChoice() ? optionsText(q) : "无",
                    "standard", q.getAnswerText(),
                    "analysis", q.getAnalysis() == null ? "无" : q.getAnalysis(),
                    "answer", PromptLoader.untrusted(AnswerRules.displayText(q.getType(), answer)));
            try {
                AiOutputValidator.Analysis a = aiService.call(AiFeature.ANALYZE_WRONG, userId, vars,
                        AiOutputValidator::parseAnalysis);
                wrongItemDao.writeAnalysis(wrongItemId, AiStatus.DONE, a.errorType(),
                        JsonUtil.toJson(new WrongItem.Analysis(a.explanation(), a.tip())));
            } catch (AiException e) {
                if (Thread.currentThread().isInterrupted()) {
                    return;
                }
                wrongItemDao.writeAnalysis(wrongItemId, AiStatus.FAILED, null, null);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("错因分析读写数据库失败", e);
        }
    }

    private static String optionsText(Question q) {
        return q.getOptions().stream().map(o -> o.getKey() + ". " + o.getText())
                .collect(Collectors.joining("；"));
    }
}
