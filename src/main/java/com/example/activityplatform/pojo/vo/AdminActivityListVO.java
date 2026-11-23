package com.example.activityplatform.pojo.vo;

import com.example.activityplatform.enumeration.ActivityStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AdminActivityListVO {
    private Long id;
    private String title;
    private Long organizerId;
    private String organizerNickname;
    private Long categoryId;
    private String categoryName;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private LocalDateTime signupDeadline;
    private String venueName;
    private String address;
    private Integer maxParticipants;
    private Integer currentParticipants;
    private ActivityStatus status;
    private String reviewReason;
    private LocalDateTime createdAt;
}