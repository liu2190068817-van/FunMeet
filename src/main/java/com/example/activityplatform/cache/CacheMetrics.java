package com.example.activityplatform.cache;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 记录缓存命中、未命中、写入、删除及异常降级次数，便于压测与可观测性统计。
 */
@Component
public class CacheMetrics {

    private final AtomicLong hitCount = new AtomicLong();
    private final AtomicLong missCount = new AtomicLong();
    private final AtomicLong writeCount = new AtomicLong();
    private final AtomicLong deleteCount = new AtomicLong();
    private final AtomicLong fallbackErrorCount = new AtomicLong();

    public void recordHit() {
        hitCount.incrementAndGet();
    }

    public void recordMiss() {
        missCount.incrementAndGet();
    }

    public void recordWrite() {
        writeCount.incrementAndGet();
    }

    public void recordDelete() {
        deleteCount.incrementAndGet();
    }

    public void recordFallbackError() {
        fallbackErrorCount.incrementAndGet();
    }

    public long getHitCount() {
        return hitCount.get();
    }

    public long getMissCount() {
        return missCount.get();
    }

    public long getWriteCount() {
        return writeCount.get();
    }

    public long getDeleteCount() {
        return deleteCount.get();
    }

    public long getFallbackErrorCount() {
        return fallbackErrorCount.get();
    }

    /**
     * 重置统计计数器（用于测试或压测前后清零）。
     */
    public void reset() {
        hitCount.set(0);
        missCount.set(0);
        writeCount.set(0);
        deleteCount.set(0);
        fallbackErrorCount.set(0);
    }
}
