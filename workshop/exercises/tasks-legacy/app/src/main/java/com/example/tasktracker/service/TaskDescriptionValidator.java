package com.example.tasktracker.service;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.LimitProperties;
import com.example.tasktracker.exception.ValidationFailedException;

@Component
public class TaskDescriptionValidator {

    private final int maxLength;

    public TaskDescriptionValidator(LimitProperties limits) {
        this.maxLength = limits.maxDescriptionLength();
    }

    /** Returns the description to store: empty text becomes {@code null}; too long text is rejected. */
    public String validate(String description) {
        if (description == null || description.isEmpty()) {
            return null;
        }
        if (description.length() > maxLength) {
            throw new ValidationFailedException(
                    "Field 'description' must be at most " + maxLength + " characters.", Constants.Fields.DESCRIPTION);
        }
        return description;
    }
}