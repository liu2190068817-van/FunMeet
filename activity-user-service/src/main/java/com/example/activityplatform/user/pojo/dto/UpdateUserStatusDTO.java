package com.example.activityplatform.user.pojo.dto;

import com.example.activityplatform.enumeration.UserStatus;
import lombok.Data;

/**
 * A09 管理员更新用户状态请求参数。
 */
@Data
public class UpdateUserStatusDTO {

    private UserStatus status;
}
