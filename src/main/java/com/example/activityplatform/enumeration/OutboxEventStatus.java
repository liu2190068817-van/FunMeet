package com.example.activityplatform.enumeration;

/**
 * 事务发件箱事件状态枚举。
 */
public enum OutboxEventStatus {
    PENDING,
    PROCESSED,
    DEAD
}
