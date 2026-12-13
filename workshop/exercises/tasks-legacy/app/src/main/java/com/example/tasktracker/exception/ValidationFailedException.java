package com.example.tasktracker.exception;

import org.springframework.http.HttpStatus;

import com.example.tasktracker.common.Constants;

public class ValidationFailedException extends TaskTrackerException {

    public ValidationFailedException(String message, String field) {
        super(HttpStatus.BAD_REQUEST, Constants.ErrorCodes.VALIDATION_FAILED, message, field);
    }
}
