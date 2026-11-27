package com.example.activityplatform.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 基于 Redis Lua 脚本的并发报名库存预扣、防重、失败补偿与取消回补服务。
 * 任何 Redis 异常均降级返回 FALLBACK，由调用方自动回退到 MySQL 悲观锁兜底方案。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RegistrationStockService {

    public enum ReserveOutcome {
        RESERVED,           // Redis 预扣名额成功，可以继续向 MySQL 写入报名记录
        ALREADY_REGISTERED, // 当前用户已经报名，不能重复报名
        FULL,               // 活动名额已满，无法继续报名
        NOT_INITIALIZED,    // Redis 中还没有初始化该活动的库存，需要先初始化再重试
        FALLBACK            // Redis 未正常完成预扣，需要走 MySQL 数据库兜底报名逻辑
    }

    private static final long STOCK_TTL_SECONDS = 600L;

    /**
     * 原子预扣脚本：
     * KEYS[1] = stockKey, KEYS[2] = usersKey
     * ARGV[1] = userId, ARGV[2] = ttlSeconds
     * 返回值：1=预扣成功, -1=未初始化, -2=重复报名, -3=名额已满
     */
    private static final DefaultRedisScript<Long> RESERVE_SCRIPT = new DefaultRedisScript<>(
            // 检查库存是否初始化
            "local stock = redis.call('GET', KEYS[1])\n" +
            "if not stock then\n" +
            "  return -1\n" +
            "end\n" +
            // 检查用户是否已报名
            "if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then\n" +
            "  return -2\n" +
            "end\n" +
            // 检查库存是否充足
            "if tonumber(stock) <= 0 then\n" +
            "  return -3\n" +
            "end\n" +
            // 扣减库存并添加用户
            "redis.call('DECR', KEYS[1])\n" +
            "redis.call('SADD', KEYS[2], ARGV[1])\n" +
            "redis.call('EXPIRE', KEYS[1], tonumber(ARGV[2]))\n" +
            "redis.call('EXPIRE', KEYS[2], tonumber(ARGV[2]))\n" +
            "return 1",
            Long.class
    );

    /**
     * 原子补偿/取消回补脚本：仅当 stockKey 存在且用户在集合中时才回补，防止重复释放或负数漂移。
     * KEYS[1] = stockKey, KEYS[2] = usersKey
     * ARGV[1] = userId, ARGV[2] = ttlSeconds
     */
    private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>(
            // 检查库存 Key 是否存在
            "if redis.call('EXISTS', KEYS[1]) == 0 then\n" +
            "  return 0\n" +
            "end\n" +
            // 从用户集合中移除用户
            "local removed = redis.call('SREM', KEYS[2], ARGV[1])\n" +
            "if removed == 1 then\n" +
            // 库存数量加一
            "  redis.call('INCR', KEYS[1])\n" +
            "  redis.call('EXPIRE', KEYS[1], tonumber(ARGV[2]))\n" +
            "  redis.call('EXPIRE', KEYS[2], tonumber(ARGV[2]))\n" +
            "  return 1\n" +
            "end\n" +
            "return 0",
            Long.class
    );

    /**
     * 候补自动转正时的原子用户替换脚本：仅将取消者从集合移除并把转正者加入集合，剩余名额保持不变（避免超卖）。
     * KEYS[1] = stockKey, KEYS[2] = usersKey
     * ARGV[1] = canceledUserId, ARGV[2] = promotedUserId, ARGV[3] = ttlSeconds
     */
    private static final DefaultRedisScript<Long> PROMOTE_SWAP_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('EXISTS', KEYS[1]) == 0 then\n" +
            "  return 0\n" +
            "end\n" +
            "redis.call('SREM', KEYS[2], ARGV[1])\n" +
            "redis.call('SADD', KEYS[2], ARGV[2])\n" +
            "redis.call('EXPIRE', KEYS[1], tonumber(ARGV[3]))\n" +
            "redis.call('EXPIRE', KEYS[2], tonumber(ARGV[3]))\n" +
            "return 1",
            Long.class
    );

    /**
     * 原子懒加载初始化脚本：仅在 stockKey 不存在时写入剩余名额和当前有效用户集合，避免并发覆盖。
     * KEYS[1] = stockKey, KEYS[2] = usersKey
     * ARGV[1] = remainingStock, ARGV[2] = ttlSeconds, ARGV[3..N] = activeUserIds
     */
    private static final DefaultRedisScript<Long> INIT_SCRIPT = new DefaultRedisScript<>(
            // 检查库存 Key 是否存在
            "if redis.call('EXISTS', KEYS[1]) == 1 then\n" +
            "  return 0\n" +
            "end\n" +
            // 设置库存数量并过期
            "redis.call('SET', KEYS[1], ARGV[1], 'EX', tonumber(ARGV[2]))\n" +
            // 清空原来的报名用户集合
            "redis.call('DEL', KEYS[2])\n" +
            // 循环添加已经报名的用户
            "for i = 3, #ARGV do\n" +
            "  redis.call('SADD', KEYS[2], ARGV[i])\n" +
            "end\n" +
            //给用户集合设置过期时间
            "if #ARGV >= 3 then\n" +
            "  redis.call('EXPIRE', KEYS[2], tonumber(ARGV[2]))\n" +
            "end\n" +
            "return 1",
            Long.class
    );

    private final StringRedisTemplate stringRedisTemplate;

    @Value("${app.cache.enabled:true}")
    private boolean cacheEnabled;

    @Value("${app.registration.mode:redis-lua}")
    private String registrationMode;

    /**
     * 判断当前是否启用了 Redis Lua 并发报名预扣模式。
     */
    public boolean isRedisLuaEnabled() {
        return cacheEnabled && "redis-lua".equalsIgnoreCase(registrationMode);
    }

    /**
     * 执行 Redis Lua 原子预扣与防重校验。
     */
    public ReserveOutcome tryReserve(Long activityId, Long userId) {
        if (!isRedisLuaEnabled()) {
            return ReserveOutcome.FALLBACK;
        }
        try {
            List<String> keys = List.of(
                    CacheKeyBuilder.registrationStockKey(activityId),
                    CacheKeyBuilder.registrationUsersKey(activityId)
            );
            // 执行 Lua 脚本进行预扣
            Long result = stringRedisTemplate.execute(
                    RESERVE_SCRIPT,
                    keys,
                    String.valueOf(userId),
                    String.valueOf(STOCK_TTL_SECONDS)
            );
            if (result == null) {
                return ReserveOutcome.FALLBACK;
            }
            if (result == 1L) {
                return ReserveOutcome.RESERVED;
            }
            if (result == -1L) {
                return ReserveOutcome.NOT_INITIALIZED;
            }
            if (result == -2L) {
                return ReserveOutcome.ALREADY_REGISTERED;
            }
            if (result == -3L) {
                return ReserveOutcome.FULL;
            }
            return ReserveOutcome.FALLBACK;
        } catch (Exception ex) {
            log.warn("Redis Lua tryReserve failed, fallback to DB. activityId={}, userId={}, reason={}",
                    activityId, userId, ex.getMessage());
            return ReserveOutcome.FALLBACK;
        }
    }

    /**
     * 从数据库快照懒加载初始化 Redis 库存与已报名用户集合。
     */
    public boolean initStockIfAbsent(Long activityId, int remainingStock, List<Long> activeUserIds) {
        if (!isRedisLuaEnabled()) {
            return false;
        }
        try {
            List<String> keys = List.of(
                    CacheKeyBuilder.registrationStockKey(activityId),
                    CacheKeyBuilder.registrationUsersKey(activityId)
            );
            List<String> args = new ArrayList<>();
            args.add(String.valueOf(Math.max(remainingStock, 0)));
            args.add(String.valueOf(STOCK_TTL_SECONDS));
            if (activeUserIds != null) {
                for (Long uid : activeUserIds) {
                    args.add(String.valueOf(uid));
                }
            }
            // 执行 Lua 脚本进行初始化
            stringRedisTemplate.execute(INIT_SCRIPT, keys, args.toArray());
            return true;
        } catch (Exception ex) {
            log.warn("Redis Lua initStockIfAbsent failed, fallback to DB. activityId={}, reason={}",
                    activityId, ex.getMessage());
            return false;
        }
    }

    /**
     * MySQL 落库失败补偿或取消报名成功后的原子名额回补。
     */
    public void releaseOrCompensate(Long activityId, Long userId) {
        if (!isRedisLuaEnabled()) {
            return;
        }
        try {
            List<String> keys = List.of(
                    CacheKeyBuilder.registrationStockKey(activityId),
                    CacheKeyBuilder.registrationUsersKey(activityId)
            );
            stringRedisTemplate.execute(
                    RELEASE_SCRIPT,
                    keys,
                    String.valueOf(userId),
                    String.valueOf(STOCK_TTL_SECONDS)
            );
        } catch (Exception ex) {
            log.warn("Redis Lua releaseOrCompensate failed, evicting keys to force rebuild. activityId={}, userId={}, reason={}",
                    activityId, userId, ex.getMessage());
            evictStock(activityId);
        }
    }

    /**
     * 取消报名触发候补自动转正后，原子替换 Redis 已占名额用户集合中的成员（不增加剩余名额）。
     */
    public void swapUserOnPromotion(Long activityId, Long canceledUserId, Long promotedUserId) {
        if (!isRedisLuaEnabled()) {
            return;
        }
        try {
            List<String> keys = List.of(
                    CacheKeyBuilder.registrationStockKey(activityId),
                    CacheKeyBuilder.registrationUsersKey(activityId)
            );
            stringRedisTemplate.execute(
                    PROMOTE_SWAP_SCRIPT,
                    keys,
                    String.valueOf(canceledUserId),
                    String.valueOf(promotedUserId),
                    String.valueOf(STOCK_TTL_SECONDS)
            );
        } catch (Exception ex) {
            log.warn("Redis Lua swapUserOnPromotion failed, evicting stock. activityId={}, reason={}",
                    activityId, ex.getMessage());
            evictStock(activityId);
        }
    }

    /**
     * 清理指定活动的 Redis 报名库存键（用于修改名额上限、取消活动、完成活动或异常重建）。
     */
    public void evictStock(Long activityId) {
        if (!cacheEnabled || activityId == null) {
            return;
        }
        try {
            stringRedisTemplate.delete(List.of(
                    CacheKeyBuilder.registrationStockKey(activityId),
                    CacheKeyBuilder.registrationUsersKey(activityId)
            ));
        } catch (Exception ex) {
            log.warn("Redis evictStock failed, ignored. activityId={}, reason={}", activityId, ex.getMessage());
        }
    }
}
