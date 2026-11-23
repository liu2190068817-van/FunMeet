package com.example.activityplatform.exception;

public class UsernameAlreadyExistsException extends RuntimeException {

    public UsernameAlreadyExistsException() {
        super("USERNAME_ALREADY_EXISTS");
    }
}