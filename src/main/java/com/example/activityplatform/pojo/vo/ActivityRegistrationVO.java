package com.example.activityplatform.pojo.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 当前用户报名成功后的确认信息。
 */
@Data
public class ActivityRegistrationVO {
    private Long registrationId;
    private Long activityId;
    private String status;
    private LocalDateTime registeredAt;
    private Integer currentParticipants;
}