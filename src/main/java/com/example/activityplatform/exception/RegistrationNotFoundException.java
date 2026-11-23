package com.example.activityplatform.exception;

/**
 * 当前用户没有该活动的报名记录。
 */
public class RegistrationNotFoundException extends RuntimeException {
    public RegistrationNotFoundException() {
        super("REGISTRATION_NOT_FOUND");
    }
}