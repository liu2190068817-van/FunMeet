package com.example.activityplatform.common.context;

import lombok.Data;

/**
 * 当前请求解析出的已认证用户上下文。
 */
@Data
public class UserContext {

    private Long userId;
    private String roleCode;
    private String requestId;
}
