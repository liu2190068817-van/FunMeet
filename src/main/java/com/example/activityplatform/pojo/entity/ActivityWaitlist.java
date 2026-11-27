package com.example.activityplatform.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.activityplatform.enumeration.WaitlistStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动候补排队实体，对应 activity_waitlist 表。
 */
@Data
@TableName("activity_waitlist")
public class ActivityWaitlist {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long activityId;

    private Long userId;

    private WaitlistStatus status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private LocalDateTime promotedAt;

    private LocalDateTime canceledAt;
}
