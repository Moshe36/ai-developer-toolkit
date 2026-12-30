package com.example.tasktracker.web.dto;

import jakarta.validation.constraints.NotNull;

public record AssignTaskRequest(@NotNull(message = "must not be null") Long memberId) {
}
