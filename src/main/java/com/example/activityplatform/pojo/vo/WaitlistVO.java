package com.example.activityplatform.pojo.vo;

import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.enumeration.WaitlistStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户候补记录与排队位次展示对象。
 */
@Data
public class WaitlistVO {

    private Long waitlistId;

    private Long activityId;

    private String activityTitle;

    private LocalDateTime activityStartAt;

    private ActivityStatus activityStatus;

    private WaitlistStatus waitlistStatus;

    /**
     * 当前排队位次（仅 WAITING 状态有效，从 1 开始；非排队状态为 null）。
     */
    private Long position;

    private LocalDateTime createdAt;

    private LocalDateTime promotedAt;
}
