package com.example.activityplatform.exception;

/**
 * 报名截止时间已过，不能新增报名。
 */
public class RegistrationDeadlinePassedException extends RuntimeException {
    public RegistrationDeadlinePassedException() {
        super("REGISTRATION_DEADLINE_PASSED");
    }
}