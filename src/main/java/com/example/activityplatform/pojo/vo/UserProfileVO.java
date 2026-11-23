package com.example.activityplatform.pojo.vo;

import lombok.Data;

/**
 * 当前登录用户可公开查看的个人资料。
 */
@Data
public class UserProfileVO {
    private Long id;
    private String username;
    private String nickname;
    private String avatarUrl;
    private String roleCode;
    private String status;
}