package com.example.activityplatform.exception;

/**
 * 活动尚未到开始时间，不能标记为已完成。
 */
public class ActivityNotStartedException extends RuntimeException {
    public ActivityNotStartedException() {
        super("ACTIVITY_NOT_STARTED");
    }
}
