package com.example.activityplatform.api.dto;

import com.example.activityplatform.enumeration.ActivityStatus;
import java.time.Instant;
import lombok.Data;

/**
 * 内部服务间传递的活动核心校验快照。
 */
@Data
public class ActivitySnapshotDTO {

    private Long id;
    private Long organizerId;
    private String title;
    private ActivityStatus status;
    private Instant startAt;
    private Instant endAt;
    private Instant signupDeadline;
    private Integer maxParticipants;
    private Integer currentParticipants;
}
