package com.example.activityplatform.pojo.vo;

import com.example.activityplatform.enumeration.ActivityStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动修改成功后返回的活动信息。
 */
@Data
public class ActivityUpdatedVO {
    private Long id;
    private String title;
    private String description;
    private Long categoryId;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private LocalDateTime signupDeadline;
    private String venueName;
    private String address;
    private Integer maxParticipants;
    private ActivityStatus status;
}
