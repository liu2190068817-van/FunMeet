package com.example.activityplatform.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 具备超时/连接/序列化异常降级能力的 Redis 缓存客户端。
 * 任何 Redis 故障仅记录日志与指标，不向外抛出异常，保证读回源 MySQL、写以 MySQL 为准。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ResilientCacheClient {

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final CacheMetrics cacheMetrics;

    @Value("${app.cache.enabled:true}")
    private boolean cacheEnabled;

    /**
     * 从 Redis 读取并反序列化为目标类型；关闭缓存、未命中或发生异常时返回 Optional.empty()。
     */
    public <T> Optional<T> get(String key, Class<T> valueType) {
        if (!cacheEnabled) {
            return Optional.empty();
        }
        try {
            String raw = stringRedisTemplate.opsForValue().get(key);
            if (raw == null) {
                cacheMetrics.recordMiss();
                return Optional.empty();
            }
            // 反序列化,把 JSON 字符串 raw 解析成 valueType 对应的 Java 对象 value
            T value = objectMapper.readValue(raw, valueType);
            cacheMetrics.recordHit();
            return Optional.ofNullable(value);
        } catch (Exception ex) {
            cacheMetrics.recordFallbackError();
            log.warn("Redis get failed, fallback to database. key={}, reason={}", key, ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * 从 Redis 读取并按泛型 TypeReference 反序列化；关闭缓存、未命中或发生异常时返回 Optional.empty()。
     */
    public <T> Optional<T> get(String key, TypeReference<T> typeReference) {
        if (!cacheEnabled) {
            return Optional.empty();
        }
        try {
            String raw = stringRedisTemplate.opsForValue().get(key);
            if (raw == null) {
                cacheMetrics.recordMiss();
                return Optional.empty();
            }
            T value = objectMapper.readValue(raw, typeReference);
            cacheMetrics.recordHit();
            return Optional.ofNullable(value);
        } catch (Exception ex) {
            cacheMetrics.recordFallbackError();
            log.warn("Redis get(TypeReference) failed, fallback to database. key={}, reason={}", key, ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * 原子递增指定键（常用于列表缓存版本号）；失败时返回 Optional.empty()。
     */
    public Optional<Long> increment(String key) {
        if (!cacheEnabled) {
            return Optional.empty();
        }
        try {
            Long value = stringRedisTemplate.opsForValue().increment(key);
            return Optional.ofNullable(value);
        } catch (Exception ex) {
            cacheMetrics.recordFallbackError();
            log.warn("Redis increment failed, ignored. key={}, reason={}", key, ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * 读取原始字符串值；关闭缓存、未命中或发生异常时返回 Optional.empty()。
     */
    public Optional<String> getRaw(String key) {
        if (!cacheEnabled) {
            return Optional.empty();
        }
        try {
            String raw = stringRedisTemplate.opsForValue().get(key);
            if (raw == null) {
                cacheMetrics.recordMiss();
                return Optional.empty();
            }
            cacheMetrics.recordHit();
            return Optional.of(raw);
        } catch (Exception ex) {
            cacheMetrics.recordFallbackError();
            log.warn("Redis getRaw failed, fallback to database. key={}, reason={}", key, ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * 将对象序列化为 JSON 并写入 Redis，附带随机 TTL 抖动防止缓存雪崩。
     * Duration baseTtl：基础过期时间  Duration maxJitter：最大随机抖动时间
     */
    public void setWithJitter(String key, Object value, Duration baseTtl, Duration maxJitter) {
        if (!cacheEnabled) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(value);
            Duration actualTtl = computeJitteredTtl(baseTtl, maxJitter);
            stringRedisTemplate.opsForValue().set(key, json, actualTtl);
            cacheMetrics.recordWrite();
        } catch (Exception ex) {
            cacheMetrics.recordFallbackError();
            log.warn("Redis setWithJitter failed, ignored. key={}, reason={}", key, ex.getMessage());
        }
    }

    /**
     * 写入原始字符串值（如空值占位符），附带随机 TTL 抖动。
     */
    public void setRawWithJitter(String key, String rawValue, Duration baseTtl, Duration maxJitter) {
        if (!cacheEnabled) {
            return;
        }
        try {
            Duration actualTtl = computeJitteredTtl(baseTtl, maxJitter);
            stringRedisTemplate.opsForValue().set(key, rawValue, actualTtl);
            cacheMetrics.recordWrite();
        } catch (Exception ex) {
            cacheMetrics.recordFallbackError();
            log.warn("Redis setRawWithJitter failed, ignored. key={}, reason={}", key, ex.getMessage());
        }
    }

    /**
     * 删除指定缓存键；Redis 不可用时记录告警并忽略，避免影响主事务。
     */
    public void delete(String key) {
        if (!cacheEnabled) {
            return;
        }
        try {
            stringRedisTemplate.delete(key);
            cacheMetrics.recordDelete();
        } catch (Exception ex) {
            cacheMetrics.recordFallbackError();
            log.warn("Redis delete failed, ignored. key={}, reason={}", key, ex.getMessage());
        }
    }

    /**
     * 检测 Redis 连接是否健康。
     */
    public boolean isHealthy() {
        if (!cacheEnabled) {
            return false;
        }
        try {
            String pong = stringRedisTemplate.getConnectionFactory().getConnection().ping();
            return "PONG".equalsIgnoreCase(pong);
        } catch (Exception ex) {
            log.warn("Redis health check failed: {}", ex.getMessage());
            return false;
        }
    }

    /**
     * 计算基础 TTL 加上 [0, maxJitter] 随机抖动后的实际过期时间。
     */
    Duration computeJitteredTtl(Duration baseTtl, Duration maxJitter) {
        if (maxJitter == null || maxJitter.isZero() || maxJitter.isNegative()) {
            return baseTtl;
        }
        // 随机抖动时间范围 [0, maxJitter]
        long jitterMillis = ThreadLocalRandom.current().nextLong(maxJitter.toMillis() + 1);
        return baseTtl.plusMillis(jitterMillis);
    }
}
