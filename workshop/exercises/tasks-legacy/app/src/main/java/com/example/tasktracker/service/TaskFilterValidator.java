package com.example.tasktracker.service;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.InvalidParameterException;

public final class TaskFilterValidator {

    private TaskFilterValidator() {
    }

    public static TaskFilter validate(TaskFilter filter) {
        if (filter.unassigned() && filter.assigneeId() != null) {
            throw new InvalidParameterException(
                    "Parameter 'unassigned' cannot be combined with 'assigneeId'.", Constants.Fields.UNASSIGNED);
        }
        return filter;
    }
}
