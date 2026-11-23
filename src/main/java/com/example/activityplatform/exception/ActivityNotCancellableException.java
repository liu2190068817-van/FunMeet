package com.example.activityplatform.exception;

/**
 * 活动状态不允许发起人执行取消操作时抛出。
 */
public class ActivityNotCancellableException extends RuntimeException {
    public ActivityNotCancellableException() {
        super("ACTIVITY_NOT_CANCELLABLE");
    }
}
