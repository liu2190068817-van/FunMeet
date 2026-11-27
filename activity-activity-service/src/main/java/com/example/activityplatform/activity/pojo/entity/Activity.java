package com.example.activityplatform.activity.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;
import lombok.Data;

/**
 * 活动实体，对应 funmeet_activity.activities 表。
 */
@Data
@TableName("activities")
public class Activity {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long organizerId;
    private Long categoryId;
    private String title;
    private String description;
    private Instant startAt;
    private Instant endAt;
    private Instant signupDeadline;
    private String venueName;
    private String address;
    private Integer maxParticipants;
    private Integer currentParticipants;
    private String status;
    private String reviewReason;
    private Long reviewedBy;
    private Instant reviewedAt;
    private Instant canceledAt;
    private Instant completedAt;
    private Instant createdAt;
    private Instant updatedAt;
}
