package com.example.activityplatform.exception;

public class CategoryNotFoundException extends RuntimeException {

    public CategoryNotFoundException() {
        super("CATEGORY_NOT_FOUND");
    }
}
