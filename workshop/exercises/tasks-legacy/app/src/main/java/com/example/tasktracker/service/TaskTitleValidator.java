package com.example.tasktracker.service;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.ValidationFailedException;

public final class TaskTitleValidator {

    private TaskTitleValidator() {
    }

    public static String validate(String title) {
        if (title == null || title.isBlank()) {
            throw new ValidationFailedException("Field 'title' must not be blank.", Constants.Fields.TITLE);
        }
        return title;
    }
}
