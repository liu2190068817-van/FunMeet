package com.example.activityplatform.registration.pojo.vo;

import java.time.Instant;
import lombok.Data;

/**
 * U14 活动有效报名名单项（跨用户服务聚合昵称与头像）。
 */
@Data
public class ActivityRegistrationListVO {

    private Long registrationId;
    private Long userId;
    private String nickname;
    private String avatarUrl;
    private Instant registeredAt;
}
