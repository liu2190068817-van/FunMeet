package com.example.activityplatform.cache;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

/**
 * 验证 ResilientCacheClient 的键规范、TTL 抖动与 Redis 故障降级行为。
 */
@ExtendWith(MockitoExtension.class)
class ResilientCacheClientTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private CacheMetrics cacheMetrics;
    private ResilientCacheClient cacheClient;

    @BeforeEach
    void setUp() {
        cacheMetrics = new CacheMetrics();
        cacheClient = new ResilientCacheClient(stringRedisTemplate, new ObjectMapper(), cacheMetrics);
        ReflectionTestUtils.setField(cacheClient, "cacheEnabled", true);
    }

    @Test
    void keyBuilderProducesVersionedKeys() {
        assertEquals("funmeet:v2:activity:42", CacheKeyBuilder.activityDetailKey(42L));
        assertEquals("funmeet:v2:activity:list:abc123", CacheKeyBuilder.activityListKey("abc123"));
    }

    @Test
    void jitteredTtlStaysWithinExpectedBounds() {
        Duration base = Duration.ofSeconds(60);
        Duration jitter = Duration.ofSeconds(15);
        for (int i = 0; i < 20; i++) {
            Duration actual = cacheClient.computeJitteredTtl(base, jitter);
            assertTrue(actual.compareTo(base) >= 0);
            assertTrue(actual.compareTo(base.plus(jitter)) <= 0);
        }
    }

    @Test
    void getFallsBackGracefullyWhenRedisUnavailable() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenThrow(new RedisConnectionFailureException("connection refused"));

        Optional<String> result = cacheClient.get("funmeet:v2:activity:1", String.class);

        assertTrue(result.isEmpty());
        assertEquals(1L, cacheMetrics.getFallbackErrorCount());
    }

    @Test
    void setAndDeleteDoNotThrowWhenRedisUnavailable() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        doThrow(new RedisConnectionFailureException("timeout"))
                .when(valueOperations).set(anyString(), anyString(), any(Duration.class));
        when(stringRedisTemplate.delete(anyString())).thenThrow(new RedisConnectionFailureException("timeout"));

        cacheClient.setWithJitter("funmeet:v2:activity:1", "payload", Duration.ofSeconds(30), Duration.ofSeconds(5));
        cacheClient.delete("funmeet:v2:activity:1");

        assertEquals(2L, cacheMetrics.getFallbackErrorCount());
    }

    @Test
    void getFallsBackWhenJsonCorrupted() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("funmeet:v2:activity:1")).thenReturn("{invalid-json");

        Optional<SampleCacheDto> result = cacheClient.get("funmeet:v2:activity:1", SampleCacheDto.class);

        assertTrue(result.isEmpty());
        assertEquals(1L, cacheMetrics.getFallbackErrorCount());
    }

    static class SampleCacheDto {
        public Long id;
        public String title;
    }
}
