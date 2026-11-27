package com.example.activityplatform.user.pojo.vo;

import lombok.Data;

/**
 * U02 登录成功响应对象。
 */
@Data
public class LoginVO {

    private String accessToken;
    private String tokenType;
    private long expiresIn;
    private String roleCode;
}
