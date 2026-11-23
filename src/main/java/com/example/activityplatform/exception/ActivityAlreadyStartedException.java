package com.example.activityplatform.exception;

/**
 * 活动已开始，不允许再报名或取消报名。
 */
public class ActivityAlreadyStartedException extends RuntimeException {
    public ActivityAlreadyStartedException() {
        super("ACTIVITY_ALREADY_STARTED");
    }
}