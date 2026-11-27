package com.example.activityplatform.outbox;

import com.example.activityplatform.enumeration.OutboxEventStatus;
import com.example.activityplatform.mapper.OutboxEventMapper;
import com.example.activityplatform.pojo.entity.OutboxEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

/**
 * 事务发件箱写入与死信重放服务。
 * 由业务 Service 在同一数据库事务内调用，确保业务表与 outbox_events 原子提交。
 */
@Service
@RequiredArgsConstructor
public class OutboxEventService {

    private static final int DEFAULT_MAX_RETRIES = 5;

    private final OutboxEventMapper outboxEventMapper;
    private final ObjectMapper objectMapper;

    /**
     * 在当前事务中记录一条“报名成功”发件箱事件。
     */
    public String recordRegistrationConfirmed(Long registrationId, Long activityId, String activityTitle, Long userId) {
        Map<String, Object> payload = Map.of(
                "registrationId", registrationId,
                "activityId", activityId,
                "activityTitle", activityTitle == null ? "" : activityTitle,
                "userId", userId
        );
        return saveEvent(UUID.randomUUID().toString(), "REGISTRATION", registrationId,
                NotificationEventConsumer.EVENT_REGISTRATION_CONFIRMED, payload);
    }

    /**
     * 在当前事务中记录一条“报名已取消”发件箱事件。
     */
    public String recordRegistrationCanceled(Long registrationId, Long activityId, String activityTitle, Long userId) {
        Map<String, Object> payload = Map.of(
                "registrationId", registrationId,
                "activityId", activityId,
                "activityTitle", activityTitle == null ? "" : activityTitle,
                "userId", userId
        );
        return saveEvent(UUID.randomUUID().toString(), "REGISTRATION", registrationId,
                "REGISTRATION_CANCELED", payload);
    }

    /**
     * 在当前事务中记录一条“活动审核通过”发件箱事件。
     */
    public String recordActivityApproved(Long activityId, String activityTitle, Long organizerId) {
        Map<String, Object> payload = Map.of(
                "activityId", activityId,
                "activityTitle", activityTitle == null ? "" : activityTitle,
                "userId", organizerId
        );
        return saveEvent(UUID.randomUUID().toString(), "ACTIVITY", activityId,
                NotificationEventConsumer.EVENT_ACTIVITY_APPROVED, payload);
    }

    /**
     * 在当前事务中记录一条“活动审核拒绝”发件箱事件。
     */
    public String recordActivityRejected(Long activityId, String activityTitle, Long organizerId, String reason) {
        Map<String, Object> payload = Map.of(
                "activityId", activityId,
                "activityTitle", activityTitle == null ? "" : activityTitle,
                "userId", organizerId,
                "reason", reason == null ? "" : reason
        );
        return saveEvent(UUID.randomUUID().toString(), "ACTIVITY", activityId,
                NotificationEventConsumer.EVENT_ACTIVITY_REJECTED, payload);
    }

    /**
     * 在当前事务中记录一条“活动已取消”发件箱事件。
     */
    public String recordActivityCanceled(Long activityId, String activityTitle) {
        Map<String, Object> payload = Map.of(
                "activityId", activityId,
                "activityTitle", activityTitle == null ? "" : activityTitle
        );
        return saveEvent(UUID.randomUUID().toString(), "ACTIVITY", activityId,
                NotificationEventConsumer.EVENT_ACTIVITY_CANCELED, payload);
    }

    /**
     * 在当前事务中记录一条“候补转正成功”发件箱事件。
     */
    public String recordWaitlistPromoted(Long waitlistId, Long activityId, String activityTitle, Long userId) {
        Map<String, Object> payload = Map.of(
                "waitlistId", waitlistId,
                "activityId", activityId,
                "activityTitle", activityTitle == null ? "" : activityTitle,
                "userId", userId
        );
        return saveEvent(UUID.randomUUID().toString(), "WAITLIST", waitlistId,
                NotificationEventConsumer.EVENT_WAITLIST_PROMOTED, payload);
    }

    /**
     * 幂等记录“活动即将开始提醒”发件箱事件：按确定性 eventId 去重，避免定时任务重复扫描生成多条事件。
     *
     * @return true 表示新写入事件，false 表示已存在被幂等跳过
     */
    public boolean recordActivityReminderIdempotently(Long activityId, String activityTitle, Long userId) {
        String deterministicEventId = "reminder:" + activityId + ":" + userId;
        Map<String, Object> payload = Map.of(
                "activityId", activityId,
                "activityTitle", activityTitle == null ? "" : activityTitle,
                "userId", userId
        );
        // 定时提醒是故意反复传同一个 "reminder:1:3"，预期之内就会撞唯一索引，所以必须 try-catch 吞掉
        try {
            saveEvent(deterministicEventId, "ACTIVITY", activityId,
                    NotificationEventConsumer.EVENT_ACTIVITY_REMINDER, payload);
            return true;
        } catch (DuplicateKeyException ex) {
            return false;
        }
    }

    /**
     * 将指定的 DEAD 死信事件重置为 PENDING，等待下一轮调度重新投递。
     */
    public boolean replayDeadEvent(String eventId) {
        return outboxEventMapper.replayDeadEvent(eventId) > 0;
    }

    private String saveEvent(String eventId, String aggregateType, Long aggregateId,
                             String eventType, Map<String, Object> payload) {
        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
        OutboxEvent event = new OutboxEvent();
        event.setEventId(eventId);
        event.setAggregateType(aggregateType);
        event.setAggregateId(aggregateId);
        event.setEventType(eventType);
        event.setPayload(objectMapper.writeValueAsString(payload));
        event.setStatus(OutboxEventStatus.PENDING);
        event.setRetryCount(0);
        event.setMaxRetries(DEFAULT_MAX_RETRIES);
        event.setNextRetryAt(nowUtc);
        event.setCreatedAt(nowUtc);
        event.setUpdatedAt(nowUtc);
        outboxEventMapper.insert(event);
        return event.getEventId();
    }
}
