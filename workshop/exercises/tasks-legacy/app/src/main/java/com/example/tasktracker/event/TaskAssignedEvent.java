package com.example.tasktracker.event;

public record TaskAssignedEvent(Long taskId, Long assigneeId, Long previousAssigneeId) {
}
