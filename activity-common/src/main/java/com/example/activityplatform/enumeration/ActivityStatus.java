package com.example.activityplatform.enumeration;

/**
 * 活动审核与生命周期状态；枚举名称与数据库 activities.status 中保存的值一致。
 */
public enum ActivityStatus {
    PENDING_REVIEW,
    REJECTED,
    PUBLISHED,
    CANCELED,
    COMPLETED
}