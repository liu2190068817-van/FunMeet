package com.example.activityplatform.api.dto;

import com.example.activityplatform.enumeration.UserStatus;
import lombok.Data;

/**
 * 内部服务间传递的用户账号状态。
 */
@Data
public class UserStatusDTO {

    private Long id;
    private String roleCode;
    private UserStatus status;
}
