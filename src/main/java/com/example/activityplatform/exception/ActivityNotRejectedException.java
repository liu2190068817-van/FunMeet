package com.example.activityplatform.exception;

/**
 * 活动当前状态不是已拒绝，不能重新提交审核。
 */
public class ActivityNotRejectedException extends RuntimeException {
    public ActivityNotRejectedException() {
        super("ACTIVITY_NOT_REJECTED");
    }
}
