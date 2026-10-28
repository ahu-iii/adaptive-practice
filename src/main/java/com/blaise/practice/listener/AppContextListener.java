package com.blaise.practice.listener;

import com.blaise.practice.ai.AiConfig;
import com.blaise.practice.service.AiTaskQueue;
import com.blaise.practice.service.DeadlineJob;
import com.blaise.practice.util.DbUtil;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Enumeration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 应用生命周期：启动时初始化连接池、AI 任务线程池（{@link AiTaskQueue}，只在 AI_ENABLED=true 时）
 * 和每分钟一次的定时任务（{@link DeadlineJob}：截止练习、自动交卷、出分、AI 任务重新入队），关闭时按相反顺序释放。
 */
@WebListener
public class AppContextListener implements ServletContextListener {

    private static final Logger LOG = Logger.getLogger(AppContextListener.class.getName());

    /** 启动后先等一会儿再跑第一轮，不和应用初始化抢连接；之后每分钟一次。 */
    private static final long FIRST_RUN_DELAY_SECONDS = 10;
    private static final long PERIOD_SECONDS = 60;

    private ScheduledExecutorService scheduler;

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        DbUtil.init();
        LOG.info("连接池已初始化");
        // 静态资源版本号，拼在 css/js/图标的 URL 上；每次部署都会变，浏览器不会用到旧文件
        sce.getServletContext().setAttribute("assetVersion", Long.toString(System.currentTimeMillis(), 36));
        // 页面用它决定显示不显示 AI 入口；改 AI_ENABLED 要重启应用
        sce.getServletContext().setAttribute("aiEnabled", AiConfig.enabled());
        if (AiConfig.enabled()) {
            AiTaskQueue.start();
        }

        // 单线程：两轮不会重叠执行；scheduleWithFixedDelay 在上一轮结束后才开始计时，一轮跑得久也不会堆积
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "deadline-job");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleWithFixedDelay(new DeadlineJob(), FIRST_RUN_DELAY_SECONDS, PERIOD_SECONDS, TimeUnit.SECONDS);
        LOG.info("定时任务已启动：每 " + PERIOD_SECONDS + " 秒截止到点的练习、自动交卷、出分、AI 任务重新入队");
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        // 先停定时任务再关连接池：正在判分的那一份要么提交、要么回滚，不会拿着已关闭的连接池出错
        if (scheduler != null) {
            scheduler.shutdownNow();
            try {
                if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                    LOG.warning("定时任务 10 秒内没有结束，继续关闭");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            LOG.info("定时任务已停止");
        }
        // AI 任务也要用连接池，先停
        AiTaskQueue.stop();
        DbUtil.close();
        deregisterJdbcDrivers();
        AbandonedConnectionCleanupThread.checkedShutdown();
        LOG.info("连接池已关闭");
    }

    /** 防止 Tomcat 重新部署时报 JDBC 驱动内存泄漏警告。 */
    private static void deregisterJdbcDrivers() {
        ClassLoader appLoader = Thread.currentThread().getContextClassLoader();
        Enumeration<Driver> drivers = DriverManager.getDrivers();
        while (drivers.hasMoreElements()) {
            Driver driver = drivers.nextElement();
            if (driver.getClass().getClassLoader() == appLoader) {
                try {
                    DriverManager.deregisterDriver(driver);
                } catch (SQLException e) {
                    LOG.log(Level.WARNING, "注销 JDBC 驱动失败", e);
                }
            }
        }
    }
}
