package com.example.activityplatform.pojo.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AdminUserListVO {
    private Long id;
    private String username;
    private String nickname;
    private String avatarUrl;
    private String roleCode;
    private String status;
    private LocalDateTime createdAt;
}
