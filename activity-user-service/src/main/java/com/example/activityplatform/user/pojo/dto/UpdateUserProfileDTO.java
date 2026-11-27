package com.example.activityplatform.user.pojo.dto;

import lombok.Data;

/**
 * U04 修改当前用户资料请求参数。
 */
@Data
public class UpdateUserProfileDTO {

    private String nickname;
    private String avatarUrl;
}
