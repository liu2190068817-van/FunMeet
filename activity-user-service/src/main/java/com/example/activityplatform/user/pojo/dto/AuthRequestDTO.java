package com.example.activityplatform.user.pojo.dto;

import lombok.Data;

/**
 * U01 用户注册与 U02 登录请求参数。
 */
@Data
public class AuthRequestDTO {

    private String username;
    private String password;
}
