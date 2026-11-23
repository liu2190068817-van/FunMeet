package com.example.activityplatform.pojo.vo;

import com.example.activityplatform.enumeration.UserStatus;
import lombok.Data;

@Data
public class AdminUserStatusVO {
    private Long id;
    private UserStatus status;
}