package com.example.tasktracker.event;

import java.time.Instant;

public record TaskDueDateChangedEvent(Long taskId, Instant previousDueDate, Instant newDueDate) {
}
