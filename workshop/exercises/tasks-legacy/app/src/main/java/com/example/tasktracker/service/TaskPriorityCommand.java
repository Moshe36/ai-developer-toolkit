package com.example.tasktracker.service;

import com.example.tasktracker.domain.TaskPriority;

public record TaskPriorityCommand(Long taskId, TaskPriority priority) {
}