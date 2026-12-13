package com.example.tasktracker.exception;

import org.springframework.http.HttpStatus;

import com.example.tasktracker.common.Constants;

public class InvalidParameterException extends TaskTrackerException {

    public InvalidParameterException(String message, String field) {
        super(HttpStatus.BAD_REQUEST, Constants.ErrorCodes.INVALID_PARAMETER, message, field);
    }
}
