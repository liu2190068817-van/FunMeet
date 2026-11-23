package com.example.activityplatform.exception;

public class InvalidUserStatusRequestException extends RuntimeException {

    public InvalidUserStatusRequestException() {
        super("INVALID_USER_STATUS_REQUEST");
    }
}