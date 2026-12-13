package com.example.tasktracker.exception;

import org.springframework.http.HttpStatus;

import com.example.tasktracker.common.Constants;

public class NotFoundException extends TaskTrackerException {

    public NotFoundException(String entityName, Object id, String field) {
        super(HttpStatus.NOT_FOUND, Constants.ErrorCodes.NOT_FOUND,
                entityName + " " + id + " does not exist.", field);
    }
}
