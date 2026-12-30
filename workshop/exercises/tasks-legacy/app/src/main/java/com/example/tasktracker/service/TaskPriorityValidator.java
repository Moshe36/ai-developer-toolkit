package com.example.tasktracker.service;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.TaskPriority;
import com.example.tasktracker.exception.ValidationFailedException;

public final class TaskPriorityValidator {

    private TaskPriorityValidator() {
    }

    public static TaskPriority validate(TaskPriority priority) {
        if (priority == null) {
            throw new ValidationFailedException("Field 'priority' must not be null.", Constants.Fields.PRIORITY);
        }
        return priority;
    }
}