package com.example.activityplatform.pojo.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动有效报名名单中的一名参与者。
 */
@Data
public class ActivityRegistrationListVO {
    private Long id;
    private Long userId;
    private String nickname;
    private String avatarUrl;
    private LocalDateTime registeredAt;
}