package com.example.tasktracker.exception;

import com.example.tasktracker.common.Constants;

public class TaskAlreadyDoneException extends ConflictException {

    public TaskAlreadyDoneException(Long taskId) {
        super(Constants.ErrorCodes.TASK_ALREADY_DONE,
                "Task " + taskId + " is already done and can no longer be changed.", null);
    }
}
