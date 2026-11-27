package com.example.activityplatform.outbox;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.activityplatform.cache.CacheKeyBuilder;
import com.example.activityplatform.cache.RegistrationStockService;
import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.enumeration.NotificationType;
import com.example.activityplatform.enumeration.WaitlistStatus;
import com.example.activityplatform.exception.ActivityNotFullException;
import com.example.activityplatform.exception.AlreadyWaitlistedException;
import com.example.activityplatform.mapper.ActivityMapper;
import com.example.activityplatform.mapper.ActivityRegistrationMapper;
import com.example.activityplatform.mapper.ActivityWaitlistMapper;
import com.example.activityplatform.mapper.NotificationMapper;
import com.example.activityplatform.mapper.OutboxEventMapper;
import com.example.activityplatform.pojo.entity.Activity;
import com.example.activityplatform.pojo.entity.ActivityRegistration;
import com.example.activityplatform.pojo.entity.ActivityWaitlist;
import com.example.activityplatform.pojo.entity.Notification;
import com.example.activityplatform.pojo.entity.OutboxEvent;
import com.example.activityplatform.pojo.vo.NotificationVO;
import com.example.activityplatform.pojo.vo.WaitlistVO;
import com.example.activityplatform.service.ActivityRegistrationService;
import com.example.activityplatform.service.ActivityWaitlistService;
import com.example.activityplatform.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 端到端验证阶段 5：活动开始前定时提醒幂等防重 + 候补排队与取消自动递补转正。
 */
@SpringBootTest
@ActiveProfiles("local")
@TestPropertySource(properties = "app.outbox.transport=in-process")
class ReminderAndWaitlistIntegrationTest {

    @Autowired
    private ActivityReminderScheduler reminderScheduler;

    @Autowired
    private OutboxRelayScheduler outboxRelayScheduler;

    @Autowired
    private ActivityRegistrationService registrationService;

    @Autowired
    private ActivityWaitlistService waitlistService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private RegistrationStockService registrationStockService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private ActivityMapper activityMapper;

    @Autowired
    private ActivityRegistrationMapper registrationMapper;

    @Autowired
    private ActivityWaitlistMapper waitlistMapper;

    @Autowired
    private NotificationMapper notificationMapper;

    @Autowired
    private OutboxEventMapper outboxEventMapper;

    @Test
    void reminderSchedulerIsIdempotentAcrossRepeatedRuns() {
        // 创建一场 6 小时后开始的已发布活动，用户 3 报名
        Activity activity = createTempPublishedActivity(2L, 5, 6);
        Long activityId = activity.getId();
        try {
            registrationService.registerActivity(activityId, 3L);

            // 连续运行 3 次定时扫描，只应生成 1 条新提醒事件，最终只落库 1 条提醒通知
            int firstEmit = reminderScheduler.scanAndEmitReminders();
            int secondEmit = reminderScheduler.scanAndEmitReminders();
            int thirdEmit = reminderScheduler.scanAndEmitReminders();
            assertTrue(firstEmit >= 1);
            assertEquals(0, secondEmit);
            assertEquals(0, thirdEmit);

            outboxRelayScheduler.processDueEvents();
            long reminderCount = notificationService.listMyNotifications(3L).stream()
                    .filter(n -> activityId.equals(n.getRelatedActivityId())
                            && n.getType() == NotificationType.ACTIVITY_REMINDER)
                    .count();
            assertEquals(1L, reminderCount);
        } finally {
            cleanupTempData(activityId);
        }
    }

    @Test
    void waitlistJoinPositionCancelAndAutoPromoteOnRegistrationCancel() {
        // 创建名额为 1 的活动
        Activity activity = createTempPublishedActivity(2L, 1, 48);
        Long activityId = activity.getId();
        try {
            // 1. 未满员时不能加入候补
            assertThrows(ActivityNotFullException.class, () -> waitlistService.joinWaitlist(activityId, 4L));

            // 2. 用户 3 报名占满 1 个名额
            registrationService.registerActivity(activityId, 3L);

            // 3. 用户 4 和用户 5 依次加入候补，位次分别为 1 和 2；重复加入抛 409
            WaitlistVO w4 = waitlistService.joinWaitlist(activityId, 4L);
            WaitlistVO w5 = waitlistService.joinWaitlist(activityId, 5L);
            assertEquals(1L, w4.getPosition());
            assertEquals(2L, w5.getPosition());
            assertThrows(AlreadyWaitlistedException.class, () -> waitlistService.joinWaitlist(activityId, 4L));

            // 4. 用户 5 退出候补（重复退出幂等）
            waitlistService.cancelWaitlist(activityId, 5L);
            waitlistService.cancelWaitlist(activityId, 5L);

            // 5. 用户 3 取消报名 -> 队首用户 4 自动转正！活动人数仍为 1，Redis 库存仍为 0 且集合中 3 换为 4
            registrationService.cancelRegistration(activityId, 3L);
            outboxRelayScheduler.processDueEvents();

            Activity reloaded = activityMapper.selectById(activityId);
            assertEquals(1, reloaded.getCurrentParticipants());
            assertEquals("0", stringRedisTemplate.opsForValue().get(CacheKeyBuilder.registrationStockKey(activityId)));
            assertFalse(Boolean.TRUE.equals(stringRedisTemplate.opsForSet()
                    .isMember(CacheKeyBuilder.registrationUsersKey(activityId), "3")));
            assertTrue(Boolean.TRUE.equals(stringRedisTemplate.opsForSet()
                    .isMember(CacheKeyBuilder.registrationUsersKey(activityId), "4")));

            // 核对用户 4 候补状态变为 PROMOTED 且收到 WAITLIST_PROMOTED 站内通知
            List<WaitlistVO> myWaitlist = waitlistService.listMyWaitlist(4L).stream()
                    .filter(w -> activityId.equals(w.getActivityId()))
                    .toList();
            assertEquals(1, myWaitlist.size());
            assertEquals(WaitlistStatus.PROMOTED, myWaitlist.get(0).getWaitlistStatus());

            List<NotificationVO> promotedNotes = notificationService.listMyNotifications(4L).stream()
                    .filter(n -> activityId.equals(n.getRelatedActivityId())
                            && n.getType() == NotificationType.WAITLIST_PROMOTED)
                    .toList();
            assertEquals(1, promotedNotes.size());
        } finally {
            cleanupTempData(activityId);
        }
    }

    private Activity createTempPublishedActivity(Long organizerId, int maxParticipants, int startAfterHours) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Activity activity = new Activity();
        activity.setOrganizerId(organizerId);
        activity.setCategoryId(1L);
        activity.setTitle("阶段5提醒与候补验证活动");
        activity.setDescription("自动化测试临时创建，用例结束自动清理。");
        activity.setSignupDeadline(now.plusHours(Math.max(1, startAfterHours - 1)));
        activity.setStartAt(now.plusHours(startAfterHours));
        activity.setEndAt(now.plusHours(startAfterHours + 2));
        activity.setVenueName("测试场地");
        activity.setAddress("测试地址");
        activity.setMaxParticipants(maxParticipants);
        activity.setCurrentParticipants(0);
        activity.setStatus(ActivityStatus.PUBLISHED);
        activityMapper.insert(activity);
        return activity;
    }

    private void cleanupTempData(Long activityId) {
        registrationStockService.evictStock(activityId);
        notificationMapper.delete(new QueryWrapper<Notification>().eq("related_activity_id", activityId));
        outboxEventMapper.delete(new QueryWrapper<OutboxEvent>().like("payload", "\"activityId\":" + activityId));
        waitlistMapper.delete(new QueryWrapper<ActivityWaitlist>().eq("activity_id", activityId));
        registrationMapper.delete(new QueryWrapper<ActivityRegistration>().eq("activity_id", activityId));
        activityMapper.deleteById(activityId);
    }
}
