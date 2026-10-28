package com.blaise.practice.service;

import com.blaise.practice.ai.AiConfig;
import com.blaise.practice.dao.AnswerRecordDao;
import com.blaise.practice.dao.WrongItemDao;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * AI 任务线程池（spec §4、§5）：外部 HTTP 慢、可能失败、没法回滚，所以 AI 调用一律不进数据库事务、不占请求线程，
 * 事务提交后交到这里异步执行。由 AppContextListener 启动和关闭，只在 AI_ENABLED=true 时启动。
 * <p>
 * 任务的“待办”记在数据库里（answer_record / wrong_item 的 ai_status = 'PENDING'），不只在内存里：
 * {@link #kick()} 扫一遍排队中的记录交给线程池，交卷判分、教师复核之后各调一次，定时任务每分钟再调一次，
 * 所以应用重启前没处理完的、线程池满了被拒绝的，都会被重新入队（spec §4 定时任务第 3 件事）。
 * 同一条记录可能被扫到多次，用 inFlight 按 key 去重，保证同一时刻只有一个线程在处理它。
 */
public final class AiTaskQueue {

    private static final Logger LOG = Logger.getLogger(AiTaskQueue.class.getName());

    /** 一次扫描最多入队多少条，剩下的下一轮再说。 */
    private static final int SCAN_LIMIT = 100;
    private static final int QUEUE_CAPACITY = 500;

    private static volatile AiTaskQueue instance;

    private final ThreadPoolExecutor pool;
    private final Set<String> inFlight = ConcurrentHashMap.newKeySet();
    private final AnswerRecordDao answerDao = new AnswerRecordDao();
    private final WrongItemDao wrongItemDao = new WrongItemDao();
    private final ShortAnswerService shortAnswerService = new ShortAnswerService();
    private final WrongAnalysisService analysisService = new WrongAnalysisService();

    private AiTaskQueue(int threads) {
        AtomicInteger seq = new AtomicInteger();
        pool = new ThreadPoolExecutor(threads, threads, 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>(QUEUE_CAPACITY), r -> {
            Thread t = new Thread(r, "ai-task-" + seq.incrementAndGet());
            t.setDaemon(true);
            return t;
        });
    }

    public static synchronized void start() {
        if (instance == null) {
            instance = new AiTaskQueue(AiConfig.threads());
            LOG.info("AI 任务线程池已启动：" + AiConfig.threads() + " 个线程，模型 " + AiConfig.model());
        }
    }

    /** 关闭时中断正在进行的调用；被中断的任务不改状态，仍是排队中，下次启动后重新入队。 */
    public static synchronized void stop() {
        AiTaskQueue q = instance;
        instance = null;
        if (q == null) {
            return;
        }
        q.pool.shutdownNow();
        try {
            if (!q.pool.awaitTermination(10, TimeUnit.SECONDS)) {
                LOG.warning("AI 任务 10 秒内没有结束，继续关闭");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        LOG.info("AI 任务线程池已停止");
    }

    /** 扫一遍排队中的 AI 任务交给线程池。AI 没开或线程池没启动时什么也不做。 */
    public static void kick() {
        submit("scan", () -> {
            AiTaskQueue q = instance;
            if (q != null) {
                q.scan();
            }
        });
    }

    /**
     * 交一个任务；同一个 key 的任务还没结束时不重复交。线程池满了直接放弃：
     * 待办状态还在数据库里，下一轮扫描会再交。
     *
     * @return true 表示交上了
     */
    public static boolean submit(String key, Runnable task) {
        AiTaskQueue q = instance;
        if (q == null || !q.inFlight.add(key)) {
            return false;
        }
        try {
            q.pool.execute(() -> {
                try {
                    task.run();
                } catch (Throwable e) {
                    LOG.log(Level.SEVERE, "AI 任务 " + key + " 出错", e);
                } finally {
                    q.inFlight.remove(key);
                }
            });
            return true;
        } catch (RejectedExecutionException e) {
            q.inFlight.remove(key);
            LOG.warning("AI 任务队列已满，" + key + " 等下一轮再交");
            return false;
        }
    }

    private void scan() {
        try {
            List<Long> grades = answerDao.findAiPending(SCAN_LIMIT);
            for (long id : grades) {
                submit("grade:" + id, () -> shortAnswerService.runAiGrade(id));
            }
            List<Long> analyses = wrongItemDao.findAiPending(SCAN_LIMIT);
            for (long id : analyses) {
                submit("analyze:" + id, () -> analysisService.runAnalysis(id, null));
            }
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "扫描排队中的 AI 任务失败，下一轮重试", e);
        }
    }
}
