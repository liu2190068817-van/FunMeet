package com.example.activityplatform.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class LoginVO {
    private String accessToken;
    private String tokenType;
    private long expiresIn;
    private String roleCode;

    @Override
    public String toString() {
        return "LoginVO[redacted]";
    }
}