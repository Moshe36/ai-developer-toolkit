package com.example.tasktracker.service;

import com.example.tasktracker.completion.CompletionRecorder;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.exception.TaskNotDoneException;

public final class TaskReopenHelper {

    public static final TaskStatus REOPEN_TARGET = TaskStatus.TODO;

    private TaskReopenHelper() {
    }

    public static boolean isReopenable(Task task) {
        return task.getStatus() == TaskStatus.DONE;
    }

    public static void requireReopenable(Task task) {
        if (!isReopenable(task)) {
            throw new TaskNotDoneException(task.getId());
        }
    }

    public static TaskStatus applyReopen(Task task, CompletionRecorder completionRecorder) {
        TaskStatus previous = task.getStatus();
        task.setStatus(REOPEN_TARGET);
        completionRecorder.clear(task);
        return previous;
    }
}
