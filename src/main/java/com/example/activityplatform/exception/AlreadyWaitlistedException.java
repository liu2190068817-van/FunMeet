package com.example.activityplatform.exception;

/**
 * 当用户已在指定活动的候补队列中时抛出。
 */
public class AlreadyWaitlistedException extends RuntimeException {

    public AlreadyWaitlistedException() {
        super("ALREADY_WAITLISTED");
    }
}
