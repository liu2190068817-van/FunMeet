package com.example.activityplatform.exception;

public class ActivityNotPendingReviewException extends RuntimeException {

    public ActivityNotPendingReviewException() {
        super("ACTIVITY_NOT_PENDING_REVIEW");
    }
}
