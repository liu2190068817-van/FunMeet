package com.example.activityplatform.pojo.vo;

import com.example.activityplatform.enumeration.ActivityStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 当前用户发起的活动列表项，包含活动摘要及生命周期状态。
 */
@Data
public class OrganizedActivityListVO {
    private Long id;
    private String title;
    private Long categoryId;
    private String categoryName;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private LocalDateTime signupDeadline;
    private String venueName;
    private String address;
    private Integer maxParticipants;
    private Integer currentParticipants;
    private ActivityStatus status;
    private String reviewReason;
    private LocalDateTime createdAt;
}