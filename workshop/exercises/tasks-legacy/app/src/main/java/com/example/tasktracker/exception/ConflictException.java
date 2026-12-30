package com.example.tasktracker.exception;

import org.springframework.http.HttpStatus;

public class ConflictException extends TaskTrackerException {

    public ConflictException(String code, String message, String field) {
        super(HttpStatus.CONFLICT, code, message, field);
    }
}
