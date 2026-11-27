package com.example.activityplatform.exception;

/**
 * 当活动仍有剩余名额、无需加入候补时抛出。
 */
public class ActivityNotFullException extends RuntimeException {

    public ActivityNotFullException() {
        super("ACTIVITY_NOT_FULL");
    }
}
