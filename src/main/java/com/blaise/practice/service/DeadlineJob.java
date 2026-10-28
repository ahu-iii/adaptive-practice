package com.blaise.practice.service;

import com.blaise.practice.dao.PracticeDao;
import com.blaise.practice.dao.SubmissionDao;

import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 每分钟一次的定时任务（spec §4，由 AppContextListener 调度）：
 * <ol>
 *     <li>把到截止时间的已发布练习改为已截止；</li>
 *     <li>截止时间已到、还在作答中的记录逐条自动交卷并判分（{@link GradingService#autoSubmit}）；</li>
 *     <li>已截止、所有答卷都已出分的练习改为已出分（只有客观题的练习在这一轮就出分）；</li>
 *     <li>排队中的 AI 任务重新入队（{@link AiTaskQueue#kick}），应用重启前没处理完的不会丢。</li>
 * </ol>
 * 每条作答记录一个事务，一条失败只记日志、下一轮再试，不影响其他人。
 * <p>
 * run() 不向外抛异常：ScheduledExecutorService 里的任务一旦抛异常，后面的轮次就再也不会执行。
 */
public class DeadlineJob implements Runnable {

    private static final Logger LOG = Logger.getLogger(DeadlineJob.class.getName());

    private final PracticeDao practiceDao = new PracticeDao();
    private final SubmissionDao submissionDao = new SubmissionDao();
    private final GradingService gradingService = new GradingService();

    @Override
    public void run() {
        try {
            runOnce(LocalDateTime.now());
        } catch (Throwable e) {
            LOG.log(Level.SEVERE, "定时任务执行失败，下一分钟重试", e);
        }
    }

    void runOnce(LocalDateTime now) throws Exception {
        int closed = practiceDao.closeDue(now);
        if (closed > 0) {
            LOG.info("已截止 " + closed + " 次练习");
        }
        List<SubmissionDao.Overdue> overdue = submissionDao.findOverdue(now);
        int submitted = 0;
        for (SubmissionDao.Overdue s : overdue) {
            if (Thread.currentThread().isInterrupted()) {
                // 应用正在关闭：剩下的下次启动后的第一轮再收
                return;
            }
            try {
                if (gradingService.autoSubmit(s, now)) {
                    submitted++;
                }
            } catch (RuntimeException e) {
                LOG.log(Level.SEVERE, "作答记录 " + s.id() + " 自动交卷失败，已回滚，下一分钟重试", e);
            }
        }
        if (submitted > 0) {
            LOG.info("自动交卷并判分 " + submitted + " 份");
        }
        int scored = practiceDao.markScoredIfDone(null);
        if (scored > 0) {
            LOG.info("已出分 " + scored + " 次练习");
        }
        // 自动交卷产生的、应用重启前没处理完的、上一轮被线程池拒绝的 AI 任务，都在这里重新入队
        AiTaskQueue.kick();
    }
}
