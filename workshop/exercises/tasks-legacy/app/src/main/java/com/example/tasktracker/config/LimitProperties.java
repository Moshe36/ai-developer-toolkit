package com.example.tasktracker.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import com.example.tasktracker.common.Constants;

@ConfigurationProperties(prefix = "tasktracker.limits")
public record LimitProperties(Integer maxDescriptionLength) {

    public LimitProperties {
        maxDescriptionLength = maxDescriptionLength == null
                ? Constants.Limits.DEFAULT_DESCRIPTION_MAX_LENGTH
                : maxDescriptionLength;
        if (maxDescriptionLength < 1 || maxDescriptionLength > Constants.Limits.DESCRIPTION_COLUMN_LENGTH) {
            throw new IllegalArgumentException("tasktracker.limits.max-description-length must be between 1 and "
                    + Constants.Limits.DESCRIPTION_COLUMN_LENGTH);
        }
    }
}