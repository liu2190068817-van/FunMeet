package com.example.activityplatform.pojo.vo;

import com.example.activityplatform.enumeration.NotificationType;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户站内通知列表展示对象。
 */
@Data
public class NotificationVO {

    private Long id;

    private NotificationType type;

    private String title;

    private String content;

    private Long relatedActivityId;

    private Boolean read;

    private LocalDateTime readAt;

    private LocalDateTime createdAt;
}
