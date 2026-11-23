package com.example.activityplatform.exception;

public class CategoryNameAlreadyExistsException extends RuntimeException {

    public CategoryNameAlreadyExistsException() {
        super("CATEGORY_NAME_EXISTS");
    }
}