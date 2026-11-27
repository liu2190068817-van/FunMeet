package com.example.activityplatform.notification.service.impl;

import com.example.activityplatform.api.event.NotificationEventDTO;
import com.example.activityplatform.notification.mapper.NotificationMapper;
import com.example.activityplatform.notification.pojo.entity.Notification;
import com.example.activityplatform.notification.service.NotificationEventService;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * 站内通知事件幂等落库服务实现。
 */
@Service
@RequiredArgsConstructor
public class NotificationEventServiceImpl implements NotificationEventService {

    private final NotificationMapper notificationMapper;

    /**
     * 基于 dedup_key 唯一索引实现严格幂等写入，重复消费安全忽略。
     */
    @Override
    public boolean saveIdempotent(NotificationEventDTO event) {
        if (event == null || event.getUserId() == null) {
            return false;
        }
        Notification notification = new Notification();
        notification.setUserId(event.getUserId());
        notification.setActivityId(event.getActivityId());
        notification.setType(event.getEventType());
        notification.setTitle(event.getTitle());
        notification.setContent(event.getContent());
        notification.setIsRead(false);
        notification.setDedupKey(event.getDedupKey());
        notification.setCreatedAt(event.getOccurredAt() == null ? Instant.now() : event.getOccurredAt());
        try {
            notificationMapper.insert(notification);
            return true;
        } catch (DuplicateKeyException ignored) {
            return false;
        }
    }
}
