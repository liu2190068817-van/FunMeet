package com.example.activityplatform.exception;

/**
 * 活动名额已满，不能新增报名。
 */
public class ActivityFullException extends RuntimeException {
    public ActivityFullException() {
        super("ACTIVITY_FULL");
    }
}