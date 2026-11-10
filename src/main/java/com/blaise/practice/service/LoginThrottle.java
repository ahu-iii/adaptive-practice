package com.blaise.practice.service;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * 登录失败限次：同一个用户名连续输错 {@link #MAX_FAILURES} 次，锁定 {@link #LOCK_MILLIS}；
 * 登录成功或管理员重置密码后清零；距上一次失败超过锁定时长的，重新从 1 数。
 * 按用户名计数（不区分大小写，和数据库的比较规则一致），不管这个用户名存不存在。
 * 计数只在内存里，重启清零——课设规模够用，多机部署要换成数据库或 Redis。
 */
public class LoginThrottle {

    public static final int MAX_FAILURES = 5;
    public static final long LOCK_MILLIS = 10 * 60 * 1000L;

    /** 有人拿随机用户名刷登录时，表里最多留这么多条，超过就清掉已经过期的。 */
    private static final int MAX_ENTRIES = 10_000;

    private record Entry(int failures, long lastFailAt, long lockedUntil) {
    }

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();
    private final LongSupplier clock;

    public LoginThrottle() {
        this(System::currentTimeMillis);
    }

    /** 测试用：传入可以拨动的时钟（毫秒）。 */
    LoginThrottle(LongSupplier clock) {
        this.clock = clock;
    }

    /** 还要锁多少秒（向上取整）；没被锁返回 0。 */
    public long lockedSeconds(String username) {
        Entry e = entries.get(key(username));
        long now = clock.getAsLong();
        if (e == null || e.lockedUntil() <= now) {
            return 0;
        }
        return (e.lockedUntil() - now + 999) / 1000;
    }

    /** 记一次失败，返回锁定前还能再试几次；返回 0 表示这次之后已经锁定。 */
    public int fail(String username) {
        long now = clock.getAsLong();
        if (entries.size() >= MAX_ENTRIES) {
            entries.values().removeIf(e -> stale(e, now));
        }
        Entry updated = entries.compute(key(username), (k, e) -> {
            int failures = e == null || stale(e, now) ? 1 : e.failures() + 1;
            return new Entry(failures, now, failures >= MAX_FAILURES ? now + LOCK_MILLIS : 0);
        });
        return Math.max(0, MAX_FAILURES - updated.failures());
    }

    public void clear(String username) {
        entries.remove(key(username));
    }

    public static String lockedMessage(long seconds) {
        return "密码输错次数太多，请 " + Math.max(1, (seconds + 59) / 60) + " 分钟后再试";
    }

    /** 锁定已经到期，或者上次失败是很久以前的事：之前的计数不再算数。 */
    private static boolean stale(Entry e, long now) {
        return e.lockedUntil() > 0 ? e.lockedUntil() <= now : now - e.lastFailAt() > LOCK_MILLIS;
    }

    private static String key(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}
