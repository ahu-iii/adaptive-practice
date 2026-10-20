package com.blaise.wrongbook.util;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * 声明式事务的最小实现：同一线程内共享一个连接，回调正常返回就提交，抛异常就回滚。
 * <pre>
 * TxManager.inTx(() -> {
 *     submissionDao.markSubmitted(...);
 *     answerDao.saveScores(...);
 *     return null;
 * });
 * </pre>
 * 事务内的 DAO 照常写 try-with-resources，拿到的连接是一个代理，close() 被忽略，
 * 真正的提交/回滚/归还由这里负责。不支持嵌套事务：内层 inTx 直接加入外层事务。
 */
public final class TxManager {

    private static final ThreadLocal<Connection> CURRENT = new ThreadLocal<>();

    @FunctionalInterface
    public interface TxCallback<T> {
        T run() throws Exception;
    }

    private TxManager() {
    }

    static Connection currentConnection() {
        return CURRENT.get();
    }

    public static <T> T inTx(TxCallback<T> callback) {
        if (CURRENT.get() != null) {
            return runUnchecked(callback);
        }
        try (Connection real = DbUtil.rawConnection()) {
            boolean oldAutoCommit = real.getAutoCommit();
            real.setAutoCommit(false);
            CURRENT.set(nonClosing(real));
            try {
                T result = callback.run();
                real.commit();
                return result;
            } catch (Exception e) {
                rollbackQuietly(real, e);
                throw propagate(e);
            } catch (Error e) {
                rollbackQuietly(real, e);
                throw e;
            } finally {
                CURRENT.remove();
                real.setAutoCommit(oldAutoCommit);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("事务连接操作失败", e);
        }
    }

    private static <T> T runUnchecked(TxCallback<T> callback) {
        try {
            return callback.run();
        } catch (Exception e) {
            throw propagate(e);
        }
    }

    private static void rollbackQuietly(Connection conn, Throwable cause) {
        try {
            conn.rollback();
        } catch (SQLException rollbackError) {
            cause.addSuppressed(rollbackError);
        }
    }

    private static RuntimeException propagate(Exception e) {
        return e instanceof RuntimeException re ? re : new IllegalStateException(e);
    }

    private static Connection nonClosing(Connection real) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("close".equals(method.getName())) {
                        return null;
                    }
                    try {
                        return method.invoke(real, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }
}
