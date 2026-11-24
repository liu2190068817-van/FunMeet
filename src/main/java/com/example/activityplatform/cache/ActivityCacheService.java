package com.example.activityplatform.cache;

import com.example.activityplatform.common.PageResult;
import com.example.activityplatform.pojo.vo.PublicActivityDetailVO;
import com.example.activityplatform.pojo.vo.PublicActivityListVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 封装公开活动详情（U07）与默认活动列表（U06）的只读缓存、防穿透、防击穿及写后失效。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ActivityCacheService {

    static final String NULL_SENTINEL = "__NULL__";
    private static final Duration DETAIL_BASE_TTL = Duration.ofMinutes(5);
    private static final Duration DETAIL_MAX_JITTER = Duration.ofSeconds(60);
    private static final Duration NULL_BASE_TTL = Duration.ofSeconds(30);
    private static final Duration NULL_MAX_JITTER = Duration.ofSeconds(10);
    private static final Duration LIST_BASE_TTL = Duration.ofSeconds(30);
    private static final Duration LIST_MAX_JITTER = Duration.ofSeconds(10);
    private static final TypeReference<PageResult<PublicActivityListVO>> LIST_PAGE_TYPE =
            new TypeReference<>() {};

    private final ResilientCacheClient cacheClient;
    private final RegistrationStockService registrationStockService;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<Long, Object> detailRebuildLocks = new ConcurrentHashMap<>();

    /**
     * 按 Cache-Aside 模式读取公开活动详情；支持空值防穿透、按 ID 细粒度互斥防击穿与 Redis 异常降级。
     * 注意：缓存中不保存动态计算的 registrationStatus，由调用方每次按 UTC 当前时间实时计算。
     * 主要解决的是：热点活动详情缓存过期时，大量请求同时查询数据库（缓存击穿）以及缓存中不存在的数据（空值防穿透）
     */
    // Supplier<PublicActivityDetailVO> dbLoader 一个能够提供 PublicActivityDetailVO 对象的函数 目的是为了没有查到缓存时，从数据库中加载数据
    public PublicActivityDetailVO getOrLoadActivityDetail(Long activityId, Supplier<PublicActivityDetailVO> dbLoader) {
        String key = CacheKeyBuilder.activityDetailKey(activityId);
        Optional<String> cached = cacheClient.getRaw(key);
        if (cached.isPresent()) {
            // 查询活动详情时，先走redis，如果redis中存在，则直接返回
            return parseCachedDetail(key, cached.get());
        }

        // 如果redis中不存在，则进行加锁，防止缓存击穿
        // 按活动 ID 细粒度互斥，防止热点详情过期瞬间大量并发穿透打到数据库
        Object lock = detailRebuildLocks.computeIfAbsent(activityId, k -> new Object());
        synchronized (lock) {
            try {
                // 双重检查，防止其它正在等待锁的线程拿到锁之后再次查询数据库，导致重复查询
                Optional<String> secondCheck = cacheClient.getRaw(key);
                if (secondCheck.isPresent()) {
                    return parseCachedDetail(key, secondCheck.get());
                }
                // 从数据库中加载数据
                PublicActivityDetailVO loaded = dbLoader.get();
                if (loaded == null) { // 如果从数据库中加载的数据为空
                    // 防穿透：缓存空值
                    cacheClient.setRawWithJitter(key, NULL_SENTINEL, NULL_BASE_TTL, NULL_MAX_JITTER);
                    return null;
                }
                // 避免把瞬时 registrationStatus 固化进缓存, 所以这里将用户相关的动态字段清空,setRegistrationStatus表示用户报名状态，后续由调用方实时计算
                loaded.setRegistrationStatus(null);
                cacheClient.setWithJitter(key, loaded, DETAIL_BASE_TTL, DETAIL_MAX_JITTER);
                return loaded;
            } finally {
                detailRebuildLocks.remove(activityId, lock);
            }
        }
    }

    /**
     * 仅对高频默认列表（无关键词、无时间范围且前 3 页）启用短 TTL 缓存；其余高维组合查询直走数据库。
     * 主要解决的是：活动列表查询条件组合过多，如何有选择地缓存高频查询，避免 Redis 缓存大量低频数据,短TTL大大降低缓存击穿的风险
     */
    public PageResult<PublicActivityListVO> getOrLoadPublicList(
            String keyword, Long categoryId, Object from, Object to, int page, int pageSize,
            Supplier<PageResult<PublicActivityListVO>> dbLoader) {
        // 判断是否为可缓存的列表查询，即是否为无关键词、无时间范围且前 3 页的查询
        boolean cacheable = (keyword == null || keyword.isEmpty())
                && from == null
                && to == null
                && page <= 3;
        if (!cacheable) {
            return dbLoader.get();
        }

        long version = getCurrentListVersion();
        String key = CacheKeyBuilder.activityListKey(version, categoryId, page, pageSize);
        Optional<PageResult<PublicActivityListVO>> cached = cacheClient.get(key, LIST_PAGE_TYPE);
        // 如果缓存中存在数据，则直接返回
        if (cached.isPresent()) {
            return cached.get();
        }

        // 如果缓存中不存在数据，则从数据库中加载数据
        PageResult<PublicActivityListVO> loaded = dbLoader.get();
        if (loaded != null) {
            // 将加载的数据写入缓存,加上随机 jitter 以分散过期时间，防止缓存雪崩
            cacheClient.setWithJitter(key, loaded, LIST_BASE_TTL, LIST_MAX_JITTER);
        }
        return loaded;
    }

    /**
     * 在当前事务提交后失效指定活动详情缓存并递增列表版本号；若无活跃事务则立即失效。有无活跃事务交给runAfterCommit自定义方法判断
     */
    public void evictActivityAndListAfterCommit(Long activityId) {
        runAfterCommit(() -> {
            if (activityId != null) {
                cacheClient.delete(CacheKeyBuilder.activityDetailKey(activityId));
            }
            cacheClient.increment(CacheKeyBuilder.activityListVersionKey());
        });
    }

    /**
     * 在当前事务提交后失效指定活动详情缓存、报名库存键并递增列表版本号（用于修改活动/取消/完成）。
     */
    public void evictActivityStockAndListAfterCommit(Long activityId) {
        runAfterCommit(() -> {
            if (activityId != null) {
                cacheClient.delete(CacheKeyBuilder.activityDetailKey(activityId));
                registrationStockService.evictStock(activityId);
            }
            cacheClient.increment(CacheKeyBuilder.activityListVersionKey());
        });
    }

    /**
     * 在当前事务提交后仅递增列表版本号（例如分类修改名称后使公开列表缓存立即失效）。
     */
    public void evictListAfterCommit() {
        // 因为列表查询只设置了高频前三页，TTL过期时间很短（30s），所以旧版本的key等过期失效，无需手动删除，这里仅递增版本号即可
        runAfterCommit(() -> cacheClient.increment(CacheKeyBuilder.activityListVersionKey()));
    }
    /**
     * 解析缓存中的活动详情，处理空值和反序列化异常。
     */
    private PublicActivityDetailVO parseCachedDetail(String key, String raw) {
        if (NULL_SENTINEL.equals(raw)) {
            return null;
        }
        try {
            return objectMapper.readValue(raw, PublicActivityDetailVO.class);
        } catch (Exception ex) {
            log.warn("Failed to deserialize cached activity detail, key={}, reason={}", key, ex.getMessage());
            cacheClient.delete(key);
            return null;
        }
    }

    // 获取当前列表版本号
    private long getCurrentListVersion() {
        Optional<String> raw = cacheClient.getRaw(CacheKeyBuilder.activityListVersionKey());
        if (raw.isEmpty()) {
            return 1L;
        }
        try {
            return Long.parseLong(raw.get());
        } catch (NumberFormatException ex) {
            return 1L;
        }
    }

    // 延迟执行。目的是保证数据库提交成功后，再执行缓存失效操作，避免数据库和 Redis 数据不一致
    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
