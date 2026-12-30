package com.example.tasktracker.service;

import java.time.Instant;

public record TaskDueDateCommand(Long taskId, Instant dueDate) {
}
