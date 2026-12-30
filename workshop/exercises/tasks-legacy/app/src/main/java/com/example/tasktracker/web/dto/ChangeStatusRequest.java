package com.example.tasktracker.web.dto;

import com.example.tasktracker.domain.TaskStatus;

import jakarta.validation.constraints.NotNull;

public record ChangeStatusRequest(@NotNull(message = "must not be null") TaskStatus status) {
}
