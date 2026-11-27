package com.example.activityplatform.common.constant;

/**
 * 网关与微服务间透传的内部请求头常量。
 */
public final class InternalHeaders {

    public static final String USER_ID = "X-User-Id";
    public static final String USER_ROLE = "X-User-Role";
    public static final String REQUEST_ID = "X-Request-Id";
    public static final String INTERNAL_CALL = "X-Internal-Call";

    private InternalHeaders() {
    }
}
