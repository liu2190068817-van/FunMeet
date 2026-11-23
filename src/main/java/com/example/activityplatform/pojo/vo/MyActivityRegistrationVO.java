package com.example.activityplatform.pojo.vo;

import com.example.activityplatform.enumeration.ActivityStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 当前用户的报名历史及对应活动摘要，区分报名状态与活动状态。
 */
@Data
public class MyActivityRegistrationVO {
    private Long registrationId;
    private Long activityId;
    private String activityTitle;
    private Long categoryId;
    private String categoryName;
    private String registrationStatus;
    private LocalDateTime registeredAt;
    private LocalDateTime registrationCanceledAt;
    private ActivityStatus activityStatus;
    private LocalDateTime activityStartAt;
    private LocalDateTime activityEndAt;
    private String venueName;
    private String address;
    private LocalDateTime activityCanceledAt;
}