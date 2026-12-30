package com.example.tasktracker.exception;

import com.example.tasktracker.common.Constants;

public class TaskNotDoneException extends ConflictException {

    public TaskNotDoneException(Long taskId) {
        super(Constants.ErrorCodes.TASK_NOT_DONE, "Task " + taskId + " is not done and cannot be reopened.", null);
    }
}