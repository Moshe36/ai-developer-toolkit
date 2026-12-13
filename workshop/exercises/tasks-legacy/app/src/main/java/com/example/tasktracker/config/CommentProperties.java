package com.example.tasktracker.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import com.example.tasktracker.common.Constants;

@ConfigurationProperties(prefix = "tasktracker.comments")
public record CommentProperties(Integer maxTextLength) {

    public CommentProperties {
        maxTextLength = maxTextLength == null ? Constants.Limits.DEFAULT_COMMENT_MAX_LENGTH : maxTextLength;
        if (maxTextLength < 1 || maxTextLength > Constants.Limits.COMMENT_COLUMN_LENGTH) {
            throw new IllegalArgumentException("tasktracker.comments.max-text-length must be between 1 and "
                    + Constants.Limits.COMMENT_COLUMN_LENGTH);
        }
    }
}
