package com.example.activityplatform.outbox;

import com.example.activityplatform.enumeration.NotificationType;
import com.example.activityplatform.mapper.ActivityRegistrationMapper;
import com.example.activityplatform.mapper.NotificationMapper;
import com.example.activityplatform.pojo.entity.Notification;
import com.example.activityplatform.pojo.entity.OutboxEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * 站内通知事件幂等消费者。
 * 按至少一次投递设计：同一事件重复到达时，依靠 notifications.dedupe_key 唯一约束保证绝不重复写入。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventConsumer {

    public static final String EVENT_REGISTRATION_CONFIRMED = "REGISTRATION_CONFIRMED";
    public static final String EVENT_REGISTRATION_CANCELED = "REGISTRATION_CANCELED";
    public static final String EVENT_ACTIVITY_APPROVED = "ACTIVITY_APPROVED";
    public static final String EVENT_ACTIVITY_REJECTED = "ACTIVITY_REJECTED";
    public static final String EVENT_ACTIVITY_CANCELED = "ACTIVITY_CANCELED";
    public static final String EVENT_ACTIVITY_REMINDER = "ACTIVITY_REMINDER";
    public static final String EVENT_WAITLIST_PROMOTED = "WAITLIST_PROMOTED";

    private final NotificationMapper notificationMapper;
    private final ActivityRegistrationMapper activityRegistrationMapper;
    private final ObjectMapper objectMapper;

    /**
     * 消费一条发件箱事件并幂等写入站内通知。
     *
     * @param event 发件箱事件
     */
    public void consume(OutboxEvent event) {
        JsonNode payload = objectMapper.readTree(event.getPayload());
        String eventType = event.getEventType();

        if (EVENT_REGISTRATION_CONFIRMED.equals(eventType)) {
            handleRegistrationConfirmed(event.getEventId(), payload);
        } else if (EVENT_REGISTRATION_CANCELED.equals(eventType)) {
            handleRegistrationCanceled(event.getEventId(), payload);
        } else if (EVENT_ACTIVITY_APPROVED.equals(eventType)) {
            handleActivityApproved(event.getEventId(), payload);
        } else if (EVENT_ACTIVITY_REJECTED.equals(eventType)) {
            handleActivityRejected(event.getEventId(), payload);
        } else if (EVENT_ACTIVITY_CANCELED.equals(eventType)) {
            handleActivityCanceled(payload);
        } else if (EVENT_ACTIVITY_REMINDER.equals(eventType)) {
            handleActivityReminder(payload);
        } else if (EVENT_WAITLIST_PROMOTED.equals(eventType)) {
            handleWaitlistPromoted(event.getEventId(), payload);
        } else {
            log.warn("Ignored unknown outbox eventType={}, eventId={}", eventType, event.getEventId());
        }
    }

    private void handleRegistrationCanceled(String eventId, JsonNode payload) {
        long userId = payload.get("userId").asLong();
        long activityId = payload.get("activityId").asLong();
        String activityTitle = payload.get("activityTitle").asText();

        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(NotificationType.REGISTRATION_CANCELED);
        notification.setTitle("取消报名通知");
        notification.setContent("您已取消活动「" + activityTitle + "」的报名，名额已释放。");
        notification.setRelatedActivityId(activityId);
        notification.setDedupeKey("reg_canceled:" + eventId + ":" + userId);
        notification.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        insertIdempotently(notification);
    }

    private void handleActivityApproved(String eventId, JsonNode payload) {
        long userId = payload.get("userId").asLong();
        long activityId = payload.get("activityId").asLong();
        String activityTitle = payload.get("activityTitle").asText();

        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(NotificationType.ACTIVITY_APPROVED);
        notification.setTitle("活动审核通过通知");
        notification.setContent("您发起的活动「" + activityTitle + "」已通过管理员审核并公开发布。");
        notification.setRelatedActivityId(activityId);
        notification.setDedupeKey("activity_approved:" + eventId + ":" + userId);
        notification.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        insertIdempotently(notification);
    }

    private void handleActivityRejected(String eventId, JsonNode payload) {
        long userId = payload.get("userId").asLong();
        long activityId = payload.get("activityId").asLong();
        String activityTitle = payload.get("activityTitle").asText();
        String reason = payload.has("reason") ? payload.get("reason").asText() : "";

        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(NotificationType.ACTIVITY_REJECTED);
        notification.setTitle("活动审核未通过通知");
        notification.setContent("您发起的活动「" + activityTitle + "」未通过审核，原因：" + reason);
        notification.setRelatedActivityId(activityId);
        notification.setDedupeKey("activity_rejected:" + eventId + ":" + userId);
        notification.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        insertIdempotently(notification);
    }

    private void handleRegistrationConfirmed(String eventId, JsonNode payload) {
        long userId = payload.get("userId").asLong();
        long activityId = payload.get("activityId").asLong();
        String activityTitle = payload.get("activityTitle").asText();

        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(NotificationType.REGISTRATION_CONFIRMED);
        notification.setTitle("报名成功通知");
        notification.setContent("您已成功报名活动「" + activityTitle + "」，请留意活动开始时间并准时参加。");
        notification.setRelatedActivityId(activityId);
        notification.setDedupeKey("reg_confirmed:" + eventId + ":" + userId);
        notification.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        insertIdempotently(notification);
    }

    private void handleActivityCanceled(JsonNode payload) {
        long activityId = payload.get("activityId").asLong();
        String activityTitle = payload.get("activityTitle").asText();

        List<Long> activeUserIds = activityRegistrationMapper.selectActiveUserIdsByActivityId(activityId);
        for (Long userId : activeUserIds) {
            Notification notification = new Notification();
            notification.setUserId(userId);
            notification.setType(NotificationType.ACTIVITY_CANCELED);
            notification.setTitle("活动取消通知");
            notification.setContent("您报名的活动「" + activityTitle + "」已取消，给您带来不便敬请谅解。");
            notification.setRelatedActivityId(activityId);
            notification.setDedupeKey("activity_canceled:" + activityId + ":" + userId);
            notification.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
            insertIdempotently(notification);
        }
    }

    private void handleActivityReminder(JsonNode payload) {
        long userId = payload.get("userId").asLong();
        long activityId = payload.get("activityId").asLong();
        String activityTitle = payload.get("activityTitle").asText();

        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(NotificationType.ACTIVITY_REMINDER);
        notification.setTitle("活动即将开始提醒");
        notification.setContent("您报名的活动「" + activityTitle + "」即将在 24 小时内开始，请提前安排好行程。");
        notification.setRelatedActivityId(activityId);
        notification.setDedupeKey("activity_reminder:" + activityId + ":" + userId);
        notification.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        insertIdempotently(notification);
    }

    private void handleWaitlistPromoted(String eventId, JsonNode payload) {
        long userId = payload.get("userId").asLong();
        long activityId = payload.get("activityId").asLong();
        String activityTitle = payload.get("activityTitle").asText();

        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(NotificationType.WAITLIST_PROMOTED);
        notification.setTitle("候补转正成功通知");
        notification.setContent("好消息！您候补的活动「" + activityTitle + "」已有名额释放，系统已自动为您转正报名成功。");
        notification.setRelatedActivityId(activityId);
        notification.setDedupeKey("waitlist_promoted:" + eventId + ":" + userId);
        notification.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        insertIdempotently(notification);
    }

    /**
     * 幂等插入站内通知：命中 dedupe_key 唯一约束时按成功忽略，保证至少一次投递不产生重复记录。
     */
    // 这里是往notification表幂等插入（dedupe_key），区别于outbox表的幂等插入（event_id）
    private void insertIdempotently(Notification notification) {
        try {
            notificationMapper.insert(notification);
        } catch (DuplicateKeyException ex) {
            log.info("Duplicate notification ignored by dedupe_key={}", notification.getDedupeKey());
        }
    }
}
