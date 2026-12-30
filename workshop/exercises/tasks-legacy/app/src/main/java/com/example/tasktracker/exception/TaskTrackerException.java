package com.example.tasktracker.exception;

import org.springframework.http.HttpStatus;

public abstract class TaskTrackerException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final String field;

    protected TaskTrackerException(HttpStatus status, String code, String message, String field) {
        super(message);
        this.status = status;
        this.code = code;
        this.field = field;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public String getField() {
        return field;
    }
}
