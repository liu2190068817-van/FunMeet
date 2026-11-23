package com.example.activityplatform.exception;

public class InvalidRegisterRequestException extends RuntimeException {

    public InvalidRegisterRequestException() {
        super("INVALID_REGISTER_REQUEST");
    }
}