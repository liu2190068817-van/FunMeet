package com.example.activityplatform.activity.pojo.dto;

import java.time.Instant;
import lombok.Data;

/**
 * 活动创建与局部更新请求参数（U08 / U09）。
 */
@Data
public class ActivityCommandDTO {

    private String title;
    private String description;
    private Long categoryId;
    private Instant startAt;
    private Instant endAt;
    private Instant signupDeadline;
    private String venueName;
    private String address;
    private Integer maxParticipants;
}
