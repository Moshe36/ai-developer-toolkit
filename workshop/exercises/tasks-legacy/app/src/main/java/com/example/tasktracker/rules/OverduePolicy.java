package com.example.tasktracker.rules;

import java.time.Instant;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;

public interface OverduePolicy {

    boolean isOverdue(Instant dueDate, TaskStatus status);

    default boolean isOverdue(Task task) {
        return isOverdue(task.getDueDate(), task.getStatus());
    }
}
