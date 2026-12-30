package com.example.tasktracker.web.dto;

import com.example.tasktracker.domain.TaskPriority;

import jakarta.validation.constraints.NotNull;

public record ChangePriorityRequest(@NotNull(message = "must not be null") TaskPriority priority) {
}