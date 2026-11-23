package com.example.activityplatform.exception;

public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException() {
        super("USER_NOT_FOUND");
    }
}