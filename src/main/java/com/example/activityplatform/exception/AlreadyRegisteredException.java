package com.example.activityplatform.exception;

/**
 * 当前用户已有该活动的有效报名记录。
 */
public class AlreadyRegisteredException extends RuntimeException {
    public AlreadyRegisteredException() {
        super("ALREADY_REGISTERED");
    }
}