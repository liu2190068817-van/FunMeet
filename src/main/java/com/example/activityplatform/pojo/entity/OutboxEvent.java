package com.example.activityplatform.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.activityplatform.enumeration.OutboxEventStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 事务发件箱事件实体，对应 outbox_events 表。
 */
@Data
@TableName("outbox_events")
public class OutboxEvent {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String eventId;

    private String aggregateType;

    private Long aggregateId;

    private String eventType;

    private String payload;

    private OutboxEventStatus status;

    private Integer retryCount;

    private Integer maxRetries;

    private LocalDateTime nextRetryAt;

    private String lastError;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private LocalDateTime processedAt;
}
