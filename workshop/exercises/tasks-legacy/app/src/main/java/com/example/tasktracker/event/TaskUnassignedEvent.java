package com.example.tasktracker.event;

public record TaskUnassignedEvent(Long taskId, Long previousAssigneeId) {
}
