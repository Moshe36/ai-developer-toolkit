package com.example.tasktracker.event;

public record TaskDescriptionChangedEvent(Long taskId, boolean hadDescription, boolean hasDescription) {
}