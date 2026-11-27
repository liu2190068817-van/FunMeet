package com.example.activityplatform.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.activityplatform.enumeration.NotificationType;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内通知实体，对应 notifications 表。
 */
@Data
@TableName("notifications")
public class Notification {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private NotificationType type;

    private String title;

    private String content;

    private Long relatedActivityId;

    private String dedupeKey;

    private LocalDateTime readAt;

    private LocalDateTime createdAt;
}
