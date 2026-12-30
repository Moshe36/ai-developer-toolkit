package com.example.tasktracker.exception;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.TaskStatus;

public class TaskNotAssignedException extends ConflictException {

    public TaskNotAssignedException(Long taskId, TaskStatus target) {
        super(Constants.ErrorCodes.TASK_NOT_ASSIGNED,
                "Task " + taskId + " needs an assignee before it can be moved to " + target + ".", null);
    }
}
