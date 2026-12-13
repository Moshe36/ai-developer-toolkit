package com.example.tasktracker.event;

import com.example.tasktracker.domain.TaskStatus;

public record TaskStatusChangedEvent(Long taskId, TaskStatus from, TaskStatus to) {
}
