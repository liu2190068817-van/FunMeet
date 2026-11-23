package com.example.activityplatform.exception;

/**
 * 活动发起人不能通过普通报名接口报名自己的活动。
 */
public class CannotRegisterOwnActivityException extends RuntimeException {
    public CannotRegisterOwnActivityException() {
        super("CANNOT_REGISTER_OWN_ACTIVITY");
    }
}