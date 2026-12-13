package com.example.tasktracker.web.dto;

import java.time.Instant;

import com.example.tasktracker.domain.TaskPriority;

import jakarta.validation.constraints.NotBlank;

public record CreateTaskRequest(@NotBlank(message = "must not be blank") String title, String description,
        Instant dueDate, TaskPriority priority) {

    public CreateTaskRequest(String title, String description, Instant dueDate) {
        this(title, description, dueDate, null);
    }

    public CreateTaskRequest(String title, String description) {
        this(title, description, null);
    }
}
