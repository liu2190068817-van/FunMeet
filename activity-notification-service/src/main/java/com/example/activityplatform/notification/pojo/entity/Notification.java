package com.example.activityplatform.notification.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;
import lombok.Data;

/**
 * 站内通知实体，对应 funmeet_notification.notifications 表。
 */
@Data
@TableName("notifications")
public class Notification {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long activityId;
    private String type;
    private String title;
    private String content;
    private Boolean isRead;
    private String dedupKey;
    private Instant createdAt;
}
