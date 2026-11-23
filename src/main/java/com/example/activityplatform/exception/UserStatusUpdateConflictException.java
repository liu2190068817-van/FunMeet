package com.example.activityplatform.exception;

public class UserStatusUpdateConflictException extends RuntimeException {

    public UserStatusUpdateConflictException() {
        super("USER_STATUS_UPDATE_CONFLICT");
    }
}