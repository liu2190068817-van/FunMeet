package com.example.activityplatform.pojo.vo;

import com.example.activityplatform.enumeration.RegistrationStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PublicActivityDetailVO {
    private Long id;
    private String title;
    private String description;
    private Long categoryId;
    private String categoryName;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private LocalDateTime signupDeadline;
    private String venueName;
    private String address;
    private Integer maxParticipants;
    private Integer currentParticipants;
    private RegistrationStatus registrationStatus;
}