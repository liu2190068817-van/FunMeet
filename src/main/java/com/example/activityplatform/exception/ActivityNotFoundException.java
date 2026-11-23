package com.example.activityplatform.exception;

public class ActivityNotFoundException extends RuntimeException {

    public ActivityNotFoundException() {
        super("ACTIVITY_NOT_FOUND");
    }
}
