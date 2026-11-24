package com.example.activityplatform.cache;

import com.example.activityplatform.common.PageResult;
import com.example.activityplatform.pojo.dto.ActivityQueryDTO;
import com.example.activityplatform.pojo.vo.PublicActivityDetailVO;
import com.example.activityplatform.pojo.vo.PublicActivityListVO;
import com.example.activityplatform.service.ActivityService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 端到端验证阶段 2 公开活动详情（U07）与默认列表（U06）的缓存命中、防穿透与版本号失效。
 */
@SpringBootTest
@ActiveProfiles("local")
class ActivityCacheIntegrationTest {

    @Autowired
    private ActivityService activityService;

    @Autowired
    private ActivityCacheService activityCacheService;

    @Autowired
    private ResilientCacheClient resilientCacheClient;

    @Autowired
    private CacheMetrics cacheMetrics;

    @Test
    void u07DetailCachesHitAndNullSentinelPreventsPenetration() {
        Long existingId = 1L;
        resilientCacheClient.delete(CacheKeyBuilder.activityDetailKey(existingId));
        cacheMetrics.reset();

        // 1. 首次查询未命中 -> 查库并回填
        PublicActivityDetailVO first = activityService.getPublicActivityDetail(existingId);
        assertNotNull(first);
        assertNotNull(first.getRegistrationStatus());
        assertTrue(cacheMetrics.getWriteCount() >= 1L);

        long hitsBefore = cacheMetrics.getHitCount();
        // 2. 二次查询命中 Redis，且实时计算 registrationStatus
        PublicActivityDetailVO second = activityService.getPublicActivityDetail(existingId);
        assertEquals(first.getId(), second.getId());
        assertEquals(first.getTitle(), second.getTitle());
        assertNotNull(second.getRegistrationStatus());
        assertEquals(hitsBefore + 1L, cacheMetrics.getHitCount());

        // 3. 不存在的活动 ID 触发短 TTL 空值缓存防穿透
        Long missingId = 999_999_999L;
        resilientCacheClient.delete(CacheKeyBuilder.activityDetailKey(missingId));
        assertThrows(com.example.activityplatform.exception.ActivityNotFoundException.class,
                () -> activityService.getPublicActivityDetail(missingId));
        long hitsBeforeNull = cacheMetrics.getHitCount();
        assertThrows(com.example.activityplatform.exception.ActivityNotFoundException.class,
                () -> activityService.getPublicActivityDetail(missingId));
        assertEquals(hitsBeforeNull + 1L, cacheMetrics.getHitCount());
        resilientCacheClient.delete(CacheKeyBuilder.activityDetailKey(missingId));
    }

    @Test
    void u06DefaultListCachesAndEvictsByVersionIncrement() {
        activityCacheService.evictListAfterCommit();
        cacheMetrics.reset();

        ActivityQueryDTO query = new ActivityQueryDTO();
        query.setPage(1);
        query.setPageSize(10);

        // 1. 首次查询回填列表缓存
        PageResult<PublicActivityListVO> first = activityService.listPublicActivities(query);
        assertNotNull(first);
        long writesAfterFirst = cacheMetrics.getWriteCount();
        assertTrue(writesAfterFirst >= 1L);

        // 2. 二次查询命中列表缓存
        long hitsBeforeSecond = cacheMetrics.getHitCount();
        PageResult<PublicActivityListVO> second = activityService.listPublicActivities(query);
        assertEquals(first.getTotal(), second.getTotal());
        assertTrue(cacheMetrics.getHitCount() > hitsBeforeSecond);

        // 3. 版本号递增后，列表缓存立即失效并重新回填
        activityCacheService.evictListAfterCommit();
        long writesBeforeThird = cacheMetrics.getWriteCount();
        PageResult<PublicActivityListVO> third = activityService.listPublicActivities(query);
        assertEquals(first.getTotal(), third.getTotal());
        assertTrue(cacheMetrics.getWriteCount() > writesBeforeThird);
    }
}
