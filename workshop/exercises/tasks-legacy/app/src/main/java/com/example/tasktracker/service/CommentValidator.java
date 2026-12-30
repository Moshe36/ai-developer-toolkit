package com.example.tasktracker.service;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.common.FieldValidationUtils;
import com.example.tasktracker.config.CommentProperties;
import com.example.tasktracker.exception.ValidationFailedException;

@Component
public class CommentValidator {

    private final int maxLength;

    public CommentValidator(CommentProperties properties) {
        this.maxLength = properties.maxTextLength();
    }

    /** Rejects a missing author id; returns it unchanged otherwise. */
    public Long validateAuthorId(Long authorId) {
        if (authorId == null) {
            throw new ValidationFailedException("Field 'authorId' must not be null.", Constants.Fields.AUTHOR_ID);
        }
        return authorId;
    }

    /** Rejects blank or too long text; returns it unchanged otherwise. */
    public String validateText(String text) {
        FieldValidationUtils.requireNotBlank(text, Constants.Fields.TEXT);
        if (text.length() > maxLength) {
            throw new ValidationFailedException("Field 'text' must be at most " + maxLength + " characters.",
                    Constants.Fields.TEXT);
        }
        return text;
    }
}
