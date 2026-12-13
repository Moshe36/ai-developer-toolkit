package com.example.tasktracker.web.dto;

import java.time.Instant;

import com.example.tasktracker.domain.TaskPriority;
import com.example.tasktracker.domain.TaskStatus;

public record TaskView(Long id, String title, String description, TaskStatus status, MemberView assignee,
        Instant dueDate, boolean overdue, Instant createdAt, Instant completedAt, TaskPriority priority) {

    public TaskView {
        priority = priority == null ? TaskPriority.MEDIUM : priority;
    }

    public TaskView(Long id, String title, String description, TaskStatus status, MemberView assignee,
            Instant dueDate, boolean overdue, Instant createdAt, Instant completedAt) {
        this(id, title, description, status, assignee, dueDate, overdue, createdAt, completedAt, null);
    }

    public TaskView(Long id, String title, String description, TaskStatus status, MemberView assignee,
            Instant dueDate, boolean overdue, Instant createdAt) {
        this(id, title, description, status, assignee, dueDate, overdue, createdAt, null);
    }

    public TaskView(Long id, String title, String description, TaskStatus status, MemberView assignee,
            Instant dueDate, Instant createdAt) {
        this(id, title, description, status, assignee, dueDate, false, createdAt, null);
    }

    public TaskView(Long id, String title, String description, TaskStatus status, MemberView assignee,
            Instant createdAt) {
        this(id, title, description, status, assignee, null, false, createdAt, null);
    }

    public TaskView(Long id, String title, TaskStatus status, MemberView assignee, Instant createdAt) {
        this(id, title, null, status, assignee, null, false, createdAt, null);
    }
}
