package com.example.activityplatform.exception;

/**
 * 当指定站内通知不存在或不属于当前用户时抛出。
 */
public class NotificationNotFoundException extends RuntimeException {

    public NotificationNotFoundException() {
        super("NOTIFICATION_NOT_FOUND");
    }
}
