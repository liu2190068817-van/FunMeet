package com.example.activityplatform.api.dto;

import com.example.activityplatform.enumeration.ActivityStatus;
import java.time.Instant;
import lombok.Data;

/**
 * 内部服务间传递的活动展示摘要。
 */
@Data
public class ActivitySummaryDTO {

    private Long id;
    private String title;
    private ActivityStatus status;
    private Instant startAt;
    private Instant endAt;
    private String venueName;
    private String address;
}
