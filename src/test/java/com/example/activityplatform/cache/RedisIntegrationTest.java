package com.example.activityplatform.cache;

import lombok.Data;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证本地 Docker Redis 连接、健康检查、JSON 读写与删除失效。
 */
@SpringBootTest
@ActiveProfiles("local")
class RedisIntegrationTest {

    @Autowired
    private ResilientCacheClient resilientCacheClient;

    @Autowired
    private CacheMetrics cacheMetrics;

    @Test
    void redisHealthReadWriteAndDeleteWorkEndToEnd() {
        assertTrue(resilientCacheClient.isHealthy());

        String key = CacheKeyBuilder.PREFIX + "stage1:smoke";
        resilientCacheClient.delete(key);
        cacheMetrics.reset();

        // 1. 冷启动未命中
        Optional<SmokePayload> cold = resilientCacheClient.get(key, SmokePayload.class);
        assertTrue(cold.isEmpty());
        assertEquals(1L, cacheMetrics.getMissCount());

        // 2. 写入并命中
        SmokePayload payload = new SmokePayload();
        payload.setId(1001L);
        payload.setTitle("奥体羽毛球局");
        resilientCacheClient.setWithJitter(key, payload, Duration.ofSeconds(30), Duration.ofSeconds(5));

        Optional<SmokePayload> warm = resilientCacheClient.get(key, SmokePayload.class);
        assertTrue(warm.isPresent());
        assertEquals(1001L, warm.get().getId());
        assertEquals("奥体羽毛球局", warm.get().getTitle());
        assertEquals(1L, cacheMetrics.getHitCount());

        // 3. 删除失效
        resilientCacheClient.delete(key);
        assertTrue(resilientCacheClient.get(key, SmokePayload.class).isEmpty());
    }

    @Data
    static class SmokePayload {
        private Long id;
        private String title;
    }
}
