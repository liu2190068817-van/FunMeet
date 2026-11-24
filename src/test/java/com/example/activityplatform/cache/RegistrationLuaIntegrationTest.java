package com.example.activityplatform.cache;

import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.exception.ActivityFullException;
import com.example.activityplatform.exception.AlreadyRegisteredException;
import com.example.activityplatform.exception.CannotRegisterOwnActivityException;
import com.example.activityplatform.mapper.ActivityMapper;
import com.example.activityplatform.mapper.ActivityRegistrationMapper;
import com.example.activityplatform.pojo.entity.Activity;
import com.example.activityplatform.service.ActivityRegistrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 端到端验证阶段 3 Redis Lua 并发报名预扣、防重、失败补偿、取消回补及高并发 0 超卖。
 */
@SpringBootTest
@ActiveProfiles("local")
class RegistrationLuaIntegrationTest {

    @Autowired
    private ActivityRegistrationService registrationService;

    @Autowired
    private RegistrationStockService registrationStockService;

    @Autowired
    private ActivityMapper activityMapper;

    @Autowired
    private ActivityRegistrationMapper registrationMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Test
    void luaReserveCompensatesOnDbFailureAndReleasesOnCancel() {
        Activity activity = createTempPublishedActivity(2L, 2);
        Long activityId = activity.getId();
        try {
            registrationStockService.evictStock(activityId);

            // 1. 发起人本人报名 -> Redis 预扣后 MySQL 拒绝，必须触发补偿归还库存（仍为 2）
            assertThrows(CannotRegisterOwnActivityException.class,
                    () -> registrationService.registerActivity(activityId, 2L));
            assertEquals("2", stringRedisTemplate.opsForValue().get(CacheKeyBuilder.registrationStockKey(activityId)));

            // 2. 正常用户 3 报名成功 -> 库存降为 1，重复报名被 Lua 快速拦截
            registrationService.registerActivity(activityId, 3L);
            assertEquals("1", stringRedisTemplate.opsForValue().get(CacheKeyBuilder.registrationStockKey(activityId)));
            assertThrows(AlreadyRegisteredException.class,
                    () -> registrationService.registerActivity(activityId, 3L));

            // 3. 正常用户 4 报名成功 -> 库存降为 0，用户 5 被 Lua 快速拦截为 FULL
            registrationService.registerActivity(activityId, 4L);
            assertEquals("0", stringRedisTemplate.opsForValue().get(CacheKeyBuilder.registrationStockKey(activityId)));
            assertThrows(ActivityFullException.class,
                    () -> registrationService.registerActivity(activityId, 5L));

            // 4. 用户 4 取消报名 -> 事务提交后 Redis 库存原子回补为 1，用户 5 可成功报名
            registrationService.cancelRegistration(activityId, 4L);
            assertEquals("1", stringRedisTemplate.opsForValue().get(CacheKeyBuilder.registrationStockKey(activityId)));
            registrationService.registerActivity(activityId, 5L);
            assertEquals("0", stringRedisTemplate.opsForValue().get(CacheKeyBuilder.registrationStockKey(activityId)));
        } finally {
            cleanupTempActivity(activityId);
        }
    }

    @Test
    void concurrentRushUnderRedisLuaPreventsOverselling() throws Exception {
        // 10 个现有用户（ID 3..12）并发抢 3 个名额
        Activity activity = createTempPublishedActivity(2L, 3);
        Long activityId = activity.getId();
        ExecutorService pool = Executors.newFixedThreadPool(10);
        try {
            registrationStockService.evictStock(activityId);
            CountDownLatch ready = new CountDownLatch(10);
            CountDownLatch start = new CountDownLatch(1);
            AtomicInteger successCount = new AtomicInteger();
            AtomicInteger fullCount = new AtomicInteger();
            List<Future<?>> futures = new ArrayList<>();

            for (long userId = 3L; userId <= 12L; userId++) {
                final long uid = userId;
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        registrationService.registerActivity(activityId, uid);
                        successCount.incrementAndGet();
                    } catch (ActivityFullException ex) {
                        fullCount.incrementAndGet();
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                }));
            }

            ready.await();
            start.countDown();
            for (Future<?> f : futures) {
                f.get();
            }

            assertEquals(3, successCount.get());
            assertEquals(7, fullCount.get());
            Activity reloaded = activityMapper.selectById(activityId);
            assertEquals(3, reloaded.getCurrentParticipants());
            assertEquals(3L, registrationMapper.countActiveByActivityId(activityId));
            assertEquals("0", stringRedisTemplate.opsForValue().get(CacheKeyBuilder.registrationStockKey(activityId)));
            assertTrue(registrationStockService.isRedisLuaEnabled());
        } finally {
            pool.shutdownNow();
            cleanupTempActivity(activityId);
        }
    }

    private Activity createTempPublishedActivity(Long organizerId, int maxParticipants) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Activity activity = new Activity();
        activity.setOrganizerId(organizerId);
        activity.setCategoryId(1L);
        activity.setTitle("阶段3并发验证临时活动");
        activity.setDescription("自动化测试临时创建，用例结束自动清理。");
        activity.setSignupDeadline(now.plusDays(1));
        activity.setStartAt(now.plusDays(2));
        activity.setEndAt(now.plusDays(2).plusHours(2));
        activity.setVenueName("测试场地");
        activity.setAddress("测试地址");
        activity.setMaxParticipants(maxParticipants);
        activity.setCurrentParticipants(0);
        activity.setStatus(ActivityStatus.PUBLISHED);
        activityMapper.insert(activity);
        return activity;
    }

    private void cleanupTempActivity(Long activityId) {
        registrationStockService.evictStock(activityId);
        registrationMapper.delete(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<com.example.activityplatform.pojo.entity.ActivityRegistration>()
                        .eq("activity_id", activityId));
        activityMapper.deleteById(activityId);
    }
}
