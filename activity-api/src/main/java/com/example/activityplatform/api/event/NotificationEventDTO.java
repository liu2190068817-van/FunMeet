package com.example.activityplatform.api.event;

import java.time.Instant;
import lombok.Data;

/**
 * 跨微服务 RocketMQ 异步通知事件统一载荷。
 */
@Data
public class NotificationEventDTO {

    private String eventId;
    private String eventType;
    private Long userId;
    private Long activityId;
    private String title;
    private String content;
    private String dedupKey;
    private Instant occurredAt;
}
