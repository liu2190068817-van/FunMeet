package com.example.activityplatform.exception;

public class InvalidCategoryRequestException extends RuntimeException {

    public InvalidCategoryRequestException() {
        super("INVALID_CATEGORY_REQUEST");
    }
}
