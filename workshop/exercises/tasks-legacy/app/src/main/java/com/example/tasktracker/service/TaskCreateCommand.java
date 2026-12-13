package com.example.tasktracker.service;

import java.time.Instant;

import com.example.tasktracker.domain.TaskPriority;

public record TaskCreateCommand(String title, String description, Instant dueDate, TaskPriority priority) {

    public TaskCreateCommand(String title, String description, Instant dueDate) {
        this(title, description, dueDate, null);
    }

    public TaskCreateCommand(String title, String description) {
        this(title, description, null);
    }
}
