package com.example.tasktracker.priority;

import com.example.tasktracker.domain.TaskPriority;

public interface TaskPriorityPolicy {

    TaskPriority resolveForCreation(TaskPriority requested);

    TaskPriority effective(TaskPriority stored);
}