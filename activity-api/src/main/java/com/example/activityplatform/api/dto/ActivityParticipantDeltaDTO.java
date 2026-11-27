package com.example.activityplatform.api.dto;

import lombok.Data;

/**
 * 内部调整活动报名人数的幂等请求参数。
 */
@Data
public class ActivityParticipantDeltaDTO {

    private String requestId;
    private Integer delta;
}
