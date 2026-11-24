package com.example.activityplatform.cache;

/**
 * 统一管理 V2.0 Redis 缓存键前缀与命名规范。
 */
public final class CacheKeyBuilder {

    public static final String PREFIX = "funmeet:v2:";

    private CacheKeyBuilder() {
    }

    /**
     * 公开活动详情缓存键：funmeet:v2:activity:{id}
     */
    public static String activityDetailKey(Long activityId) {
        return PREFIX + "activity:" + activityId;
    }

    /**
     * 公开活动列表版本号键（通过 INCR 实现 O(1) 批量失效，避免 KEYS * 阻塞）。
     */
    public static String activityListVersionKey() {
        // 给后面查看版本号用的
        return PREFIX + "activity:list:ver";
    }

    /**
     * 公开活动列表缓存键：funmeet:v2:activity:list:v{ver}:cat:{cat}:p:{page}:s:{size}
     */
    public static String activityListKey(long version, Long categoryId, int page, int pageSize) {
        String catPart = categoryId == null ? "all" : String.valueOf(categoryId);
        return PREFIX + "activity:list:v" + version + ":cat:" + catPart + ":p:" + page + ":s:" + pageSize;
    }

    /**
     * 公开活动列表缓存键：funmeet:v2:activity:list:{queryHash}
     */
    public static String activityListKey(String queryHash) {
        return PREFIX + "activity:list:" + queryHash;
    }

    /**
     * 报名剩余名额库存键：funmeet:v2:reg:stock:{activityId}
     */
    public static String registrationStockKey(Long activityId) {
        return PREFIX + "reg:stock:" + activityId;
    }

    /**
     * 活动已占名额用户集合键：funmeet:v2:reg:users:{activityId}
     */
    public static String registrationUsersKey(Long activityId) {
        return PREFIX + "reg:users:" + activityId;
    }
}
