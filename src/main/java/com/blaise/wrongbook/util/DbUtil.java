package com.blaise.wrongbook.util;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * 连接池入口。由 AppContextListener 在启动时 init()、关闭时 close()。
 * DAO 一律通过 {@link #getConnection()} 取连接并用 try-with-resources 关闭；
 * 处于 {@link TxManager} 事务中时，拿到的是事务连接，close() 不会真正归还。
 */
public final class DbUtil {

    private static volatile HikariDataSource dataSource;

    private DbUtil() {
    }

    public static synchronized void init() {
        if (dataSource != null) {
            return;
        }
        HikariConfig config = new HikariConfig();
        // 驱动在 WEB-INF/lib 里，Tomcat 下 DriverManager 不一定能自动发现，显式指定
        config.setDriverClassName("com.mysql.cj.jdbc.Driver");
        config.setJdbcUrl(Env.require("DB_URL"));
        config.setUsername(Env.require("DB_USER"));
        config.setPassword(Env.get("DB_PASSWORD", ""));
        config.setMaximumPoolSize(Env.getInt("DB_POOL_SIZE", 10));
        config.setPoolName("wrongbook-pool");
        dataSource = new HikariDataSource(config);
    }

    public static Connection getConnection() throws SQLException {
        Connection txConn = TxManager.currentConnection();
        if (txConn != null) {
            return txConn;
        }
        return rawConnection();
    }

    static Connection rawConnection() throws SQLException {
        HikariDataSource ds = dataSource;
        if (ds == null) {
            throw new IllegalStateException("连接池未初始化");
        }
        return ds.getConnection();
    }

    public static synchronized void close() {
        if (dataSource != null) {
            dataSource.close();
            dataSource = null;
        }
    }
}
