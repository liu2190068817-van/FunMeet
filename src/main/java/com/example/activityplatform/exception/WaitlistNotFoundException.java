package com.example.activityplatform.exception;

/**
 * 当用户未在指定活动中存在候补记录时抛出。
 */
public class WaitlistNotFoundException extends RuntimeException {

    public WaitlistNotFoundException() {
        super("WAITLIST_NOT_FOUND");
    }
}
