package com.example.activityplatform.exception;

public class InvalidUserProfileRequestException extends RuntimeException {

    public InvalidUserProfileRequestException() {
        super("INVALID_USER_PROFILE");
    }
}