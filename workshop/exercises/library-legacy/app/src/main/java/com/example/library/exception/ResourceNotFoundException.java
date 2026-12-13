package com.example.library.exception;

public class ResourceNotFoundException extends LibraryException {

    public ResourceNotFoundException(String entityName, Object id) {
        super(ErrorCode.NOT_FOUND, entityName + " with id " + id + " was not found.", null);
    }

    protected ResourceNotFoundException(String message) {
        super(ErrorCode.NOT_FOUND, message, null);
    }
}