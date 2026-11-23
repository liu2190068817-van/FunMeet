package com.example.activityplatform.pojo.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 用户修改自己活动时允许提交的可选字段；未提交的字段保持原值。
 */
@Data
public class UpdateActivityDTO {
    @Size(max = 100)
    private String title;

    private String description;

    @Positive
    private Long categoryId;

    private OffsetDateTime startAt;

    private OffsetDateTime endAt;

    private OffsetDateTime signupDeadline;

    @Size(max = 120)
    private String venueName;

    @Size(max = 255)
    private String address;

    @Positive
    private Integer maxParticipants;
}
