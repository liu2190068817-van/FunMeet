package com.example.activityplatform.registration.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;
import lombok.Data;

/**
 * 活动候补队列实体，对应 funmeet_registration.activity_waitlists 表。
 */
@Data
@TableName("activity_waitlists")
public class ActivityWaitlist {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long activityId;
    private Long userId;
    private String status;
    private Instant createdAt;
    private Instant updatedAt;
}
