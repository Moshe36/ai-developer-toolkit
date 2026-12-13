package com.example.tasktracker.event;

import java.time.Instant;

public record TaskCompletedEvent(Long taskId, Instant completedAt) {
}
