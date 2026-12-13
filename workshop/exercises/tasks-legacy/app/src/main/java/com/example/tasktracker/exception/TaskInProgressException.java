package com.example.tasktracker.exception;

import com.example.tasktracker.common.Constants;

public class TaskInProgressException extends ConflictException {

    public TaskInProgressException(Long taskId) {
        super(Constants.ErrorCodes.TASK_IN_PROGRESS,
                "Task " + taskId + " is in progress and cannot be unassigned.", null);
    }
}
