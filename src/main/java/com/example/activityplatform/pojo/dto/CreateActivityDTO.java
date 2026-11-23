package com.example.activityplatform.pojo.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 用户提交新活动时允许提供的业务字段；发起人和审核状态由服务端设置。
 */
@Data
public class CreateActivityDTO {
    @NotBlank
    @Size(max = 100)
    private String title;

    @NotBlank
    private String description;

    @NotNull
    @Positive
    private Long categoryId;

    @NotNull
    private OffsetDateTime startAt;

    @NotNull
    private OffsetDateTime endAt;

    @NotNull
    private OffsetDateTime signupDeadline;

    @NotBlank
    @Size(max = 120)
    private String venueName;

    @NotBlank
    @Size(max = 255)
    private String address;

    @NotNull
    @Positive
    private Integer maxParticipants;

    /**
     * 校验报名截止、开始和结束时间必须严格按先后顺序排列。
     */
    @AssertTrue
    public boolean isTimeSequenceValid() {
        return signupDeadline == null || startAt == null || endAt == null
                || (signupDeadline.isBefore(startAt) && startAt.isBefore(endAt));
    }
}