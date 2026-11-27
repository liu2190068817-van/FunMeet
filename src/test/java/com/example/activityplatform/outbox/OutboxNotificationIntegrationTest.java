package com.example.activityplatform.outbox;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.activityplatform.cache.RegistrationStockService;
import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.enumeration.NotificationType;
import com.example.activityplatform.enumeration.OutboxEventStatus;
import com.example.activityplatform.exception.NotificationNotFoundException;
import com.example.activityplatform.mapper.ActivityMapper;
import com.example.activityplatform.mapper.ActivityRegistrationMapper;
import com.example.activityplatform.mapper.NotificationMapper;
import com.example.activityplatform.mapper.OutboxEventMapper;
import com.example.activityplatform.pojo.entity.Activity;
import com.example.activityplatform.pojo.entity.ActivityRegistration;
import com.example.activityplatform.pojo.entity.Notification;
import com.example.activityplatform.pojo.entity.OutboxEvent;
import com.example.activityplatform.pojo.vo.NotificationVO;
import com.example.activityplatform.service.ActivityRegistrationService;
import com.example.activityplatform.service.ActivityService;
import com.example.activityplatform.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 端到端验证阶段 4：Outbox 事务发件箱、幂等消费、失败重试与死信重放、以及 N01-N03 通知接口。
 */
@SpringBootTest
@ActiveProfiles("local")
@TestPropertySource(properties = "app.outbox.transport=in-process")
class OutboxNotificationIntegrationTest {

    @Autowired
    private ActivityRegistrationService registrationService;

    @Autowired
    private ActivityService activityService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private OutboxEventService outboxEventService;

    @Autowired
    private OutboxRelayScheduler outboxRelayScheduler;

    @Autowired
    private NotificationEventConsumer notificationEventConsumer;

    @Autowired
    private RegistrationStockService registrationStockService;

    @Autowired
    private ActivityMapper activityMapper;

    @Autowired
    private ActivityRegistrationMapper registrationMapper;

    @Autowired
    private NotificationMapper notificationMapper;

    @Autowired
    private OutboxEventMapper outboxEventMapper;

    @Test
    void registrationAndCancelEmitOutboxAndDeliverNotificationsWithReadFlow() {
        Activity activity = createTempPublishedActivity(2L, 10);
        Long activityId = activity.getId();
        try {
            // 1. 用户 3 和用户 4 报名 -> 同事务写 Outbox -> 主动触发 Relay 投递
            registrationService.registerActivity(activityId, 3L);
            registrationService.registerActivity(activityId, 4L);
            outboxRelayScheduler.processDueEvents();

            List<NotificationVO> user3List = notificationService.listMyNotifications(3L).stream()
                    .filter(n -> activityId.equals(n.getRelatedActivityId()))
                    .toList();
            assertEquals(1, user3List.size());
            assertEquals(NotificationType.REGISTRATION_CONFIRMED, user3List.get(0).getType());
            assertFalse(user3List.get(0).getRead());

            long unreadBefore = notificationService.countMyUnreadNotifications(3L).getUnreadCount();
            assertTrue(unreadBefore >= 1L);

            // 2. N03 标记已读（他人无法操作，本人重复标记幂等）
            Long notificationId = user3List.get(0).getId();
            assertThrows(NotificationNotFoundException.class,
                    () -> notificationService.markNotificationAsRead(4L, notificationId));
            notificationService.markNotificationAsRead(3L, notificationId);
            notificationService.markNotificationAsRead(3L, notificationId);
            assertEquals(unreadBefore - 1L, notificationService.countMyUnreadNotifications(3L).getUnreadCount());

            // 3. 发起人 2 取消活动 -> 同事务写 ACTIVITY_CANCELED -> 投递后用户 3 和 4 都收到取消通知
            activityService.cancelOrganizedActivity(2L, activityId);
            outboxRelayScheduler.processDueEvents();

            long user3CancelCount = notificationService.listMyNotifications(3L).stream()
                    .filter(n -> activityId.equals(n.getRelatedActivityId())
                            && n.getType() == NotificationType.ACTIVITY_CANCELED)
                    .count();
            long user4CancelCount = notificationService.listMyNotifications(4L).stream()
                    .filter(n -> activityId.equals(n.getRelatedActivityId())
                            && n.getType() == NotificationType.ACTIVITY_CANCELED)
                    .count();
            assertEquals(1L, user3CancelCount);
            assertEquals(1L, user4CancelCount);
        } finally {
            cleanupTempData(activityId);
        }
    }

    @Test
    void duplicateConsumptionIsIdempotentAndDeadEventCanReplay() {
        Activity activity = createTempPublishedActivity(2L, 5);
        Long activityId = activity.getId();
        String deadEventId = "dead-" + UUID.randomUUID();
        try {
            // 1. 同一事件重复消费两次，依靠 dedupe_key 唯一约束只落库 1 条通知
            OutboxEvent validEvent = new OutboxEvent();
            validEvent.setEventId("idem-" + UUID.randomUUID());
            validEvent.setEventType(NotificationEventConsumer.EVENT_REGISTRATION_CONFIRMED);
            validEvent.setPayload("{\"registrationId\":1,\"activityId\":" + activityId
                    + ",\"activityTitle\":\"幂等测试活动\",\"userId\":5}");
            notificationEventConsumer.consume(validEvent);
            notificationEventConsumer.consume(validEvent);

            long count = notificationMapper.selectCount(new QueryWrapper<Notification>()
                    .eq("related_activity_id", activityId)
                    .eq("user_id", 5L));
            assertEquals(1L, count);

            // 2. 构造非法 JSON 事件模拟连续失败 -> 超过 maxRetries 转入 DEAD -> 修复 payload 后重放恢复 PROCESSED
            LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);
            OutboxEvent broken = new OutboxEvent();
            broken.setEventId(deadEventId);
            broken.setAggregateType("REGISTRATION");
            broken.setAggregateId(999L);
            broken.setEventType(NotificationEventConsumer.EVENT_REGISTRATION_CONFIRMED);
            broken.setPayload("{broken-json");
            broken.setStatus(OutboxEventStatus.PENDING);
            broken.setRetryCount(0);
            broken.setMaxRetries(2);
            broken.setNextRetryAt(nowUtc);
            broken.setCreatedAt(nowUtc);
            broken.setUpdatedAt(nowUtc);
            outboxEventMapper.insert(broken);

            // 第 1 次失败 -> retryCount = 1，仍为 PENDING
            outboxRelayScheduler.dispatchSingleEvent(outboxEventMapper.selectById(broken.getId()));
            OutboxEvent afterFirst = outboxEventMapper.selectById(broken.getId());
            assertEquals(OutboxEventStatus.PENDING, afterFirst.getStatus());
            assertEquals(1, afterFirst.getRetryCount());

            // 第 2 次失败 -> 达到 maxRetries(2)，转入 DEAD
            outboxRelayScheduler.dispatchSingleEvent(afterFirst);
            OutboxEvent afterSecond = outboxEventMapper.selectById(broken.getId());
            assertEquals(OutboxEventStatus.DEAD, afterSecond.getStatus());

            // 修复 payload 并调用重放接口 -> 恢复 PENDING 并成功投递为 PROCESSED
            afterSecond.setPayload("{\"registrationId\":999,\"activityId\":" + activityId
                    + ",\"activityTitle\":\"死信重放活动\",\"userId\":6}");
            outboxEventMapper.updateById(afterSecond);
            assertTrue(outboxEventService.replayDeadEvent(deadEventId));

            outboxRelayScheduler.dispatchSingleEvent(outboxEventMapper.selectById(broken.getId()));
            OutboxEvent replayed = outboxEventMapper.selectById(broken.getId());
            assertEquals(OutboxEventStatus.PROCESSED, replayed.getStatus());
            assertEquals(1L, notificationMapper.selectCount(new QueryWrapper<Notification>()
                    .eq("related_activity_id", activityId)
                    .eq("user_id", 6L)));
        } finally {
            outboxEventMapper.delete(new QueryWrapper<OutboxEvent>().eq("event_id", deadEventId));
            cleanupTempData(activityId);
        }
    }

    private Activity createTempPublishedActivity(Long organizerId, int maxParticipants) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Activity activity = new Activity();
        activity.setOrganizerId(organizerId);
        activity.setCategoryId(1L);
        activity.setTitle("阶段4通知验证临时活动");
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

    private void cleanupTempData(Long activityId) {
        registrationStockService.evictStock(activityId);
        notificationMapper.delete(new QueryWrapper<Notification>().eq("related_activity_id", activityId));
        outboxEventMapper.delete(new QueryWrapper<OutboxEvent>().like("payload", "\"activityId\":" + activityId));
        registrationMapper.delete(new QueryWrapper<ActivityRegistration>().eq("activity_id", activityId));
        activityMapper.deleteById(activityId);
    }
}
