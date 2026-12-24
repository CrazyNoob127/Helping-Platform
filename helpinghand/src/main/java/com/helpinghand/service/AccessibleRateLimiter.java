package com.helpinghand.service;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 轻量内存限流器（固定窗口计数），用于免登录发布 / 匿名查询接口的基础防刷。
 * 单机部署足够；若后续多实例部署可替换为 Redis 计数。
 */
@Component
public class AccessibleRateLimiter {

    private static final class Window {
        long start;
        int count;
    }

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final AtomicLong lastSweep = new AtomicLong(System.currentTimeMillis());

    /**
     * 尝试获取一次配额。
     *
     * @return true 表示放行，false 表示超出限制
     */
    public boolean tryAcquire(String key, int limit, long windowMillis) {
        long now = System.currentTimeMillis();
        sweepIfNeeded(now, windowMillis);
        Window window = windows.computeIfAbsent(key, k -> new Window());
        synchronized (window) {
            if (window.start == 0 || now - window.start >= windowMillis) {
                window.start = now;
                window.count = 0;
            }
            if (window.count >= limit) {
                return false;
            }
            window.count++;
            return true;
        }
    }

    /** 距离窗口重置的剩余秒数（至少 1 秒），便于调用方提示稍后再试 */
    public long retryAfterSeconds(String key, long windowMillis) {
        Window window = windows.get(key);
        if (window == null) {
            return 1;
        }
        synchronized (window) {
            long remaining = window.start + windowMillis - System.currentTimeMillis();
            return Math.max(1, (remaining + 999) / 1000);
        }
    }

    private void sweepIfNeeded(long now, long windowMillis) {
        // 每 5 分钟最多清理一次，避免哈希表无限增长
        long last = lastSweep.get();
        if (now - last < 5 * 60 * 1000L) {
            return;
        }
        if (lastSweep.compareAndSet(last, now)) {
            windows.entrySet().removeIf(e -> now - e.getValue().start > Math.max(windowMillis, 10 * 60 * 1000L));
        }
    }
}