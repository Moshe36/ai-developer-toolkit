package com.example.tasktracker.rules;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.LimitProperties;
import com.example.tasktracker.exception.ValidationFailedException;

@Component
public class DescriptionMaxLengthRule implements TaskDescriptionRule {

    private final int maxLength;

    public DescriptionMaxLengthRule(LimitProperties limits) {
        this.maxLength = limits.maxDescriptionLength();
    }

    @Override
    public void check(String description) {
        if (description != null && description.length() > maxLength) {
            throw new ValidationFailedException(
                    "Field 'description' must be at most " + maxLength + " characters.", Constants.Fields.DESCRIPTION);
        }
    }
}