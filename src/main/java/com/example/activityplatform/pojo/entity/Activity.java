package com.example.activityplatform.pojo.entity;

import com.example.activityplatform.enumeration.ActivityStatus;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@TableName("activities")
public class Activity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long organizerId;
    private Long categoryId;
    private String title;
    private String description;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private LocalDateTime signupDeadline;
    private String venueName;
    private String address;
    private Integer maxParticipants;
    private Integer currentParticipants;
    private ActivityStatus status;
    private String reviewReason;
    private Long reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime canceledAt;
    private LocalDateTime completedAt;
}