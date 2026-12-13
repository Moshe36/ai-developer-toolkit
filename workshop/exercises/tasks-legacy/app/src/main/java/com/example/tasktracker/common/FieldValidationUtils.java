package com.example.tasktracker.common;

import com.example.tasktracker.exception.ValidationFailedException;

public final class FieldValidationUtils {

    private FieldValidationUtils() {
    }

    public static String requireNotBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new ValidationFailedException("Field '" + field + "' must not be blank.", field);
        }
        return value;
    }
}
