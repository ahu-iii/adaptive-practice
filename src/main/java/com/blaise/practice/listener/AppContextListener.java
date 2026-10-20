package com.blaise.practice.listener;

import com.blaise.practice.util.DbUtil;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Enumeration;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 应用生命周期：启动时初始化连接池，关闭时释放。
 * 后续里程碑在这里加：AI 任务线程池（M5）、每分钟一次的定时任务（M3）。
 */
@WebListener
public class AppContextListener implements ServletContextListener {

    private static final Logger LOG = Logger.getLogger(AppContextListener.class.getName());

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        DbUtil.init();
        LOG.info("连接池已初始化");
        // 静态资源版本号，拼在 css/js/图标的 URL 上；每次部署都会变，浏览器不会用到旧文件
        sce.getServletContext().setAttribute("assetVersion", Long.toString(System.currentTimeMillis(), 36));
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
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
