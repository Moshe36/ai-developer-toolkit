package com.example.tasktracker.event;

import com.example.tasktracker.domain.TaskPriority;

public record TaskPriorityChangedEvent(Long taskId, TaskPriority previous, TaskPriority current) {
}