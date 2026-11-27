package com.example.activityplatform.registration.pojo.vo;

import com.example.activityplatform.enumeration.ActivityStatus;
import java.time.Instant;
import lombok.Data;

/**
 * U17 我的报名记录项（跨活动服务聚合活动摘要）。
 */
@Data
public class MyActivityRegistrationVO {

    private Long registrationId;
    private Long activityId;
    private String registrationStatus;
    private Instant registeredAt;
    private Instant canceledAt;
    private String title;
    private ActivityStatus activityStatus;
    private Instant startAt;
    private Instant endAt;
    private String venueName;
    private String address;
}
