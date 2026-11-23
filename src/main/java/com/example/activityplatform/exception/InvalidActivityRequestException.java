package com.example.activityplatform.exception;

public class InvalidActivityRequestException extends RuntimeException {

    public InvalidActivityRequestException() {
        super("INVALID_ACTIVITY_REQUEST");
    }
}