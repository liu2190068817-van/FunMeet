package com.example.activityplatform.pojo.vo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class PublicActivityListVO {
    private Long id;
    private String title;
    private Long categoryId;
    private String categoryName;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private LocalDateTime signupDeadline;
    private String venueName;
    private String address;
    private Integer maxParticipants;
    private Integer currentParticipants;
}
