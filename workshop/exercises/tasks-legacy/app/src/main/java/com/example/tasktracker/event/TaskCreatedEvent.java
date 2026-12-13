package com.example.tasktracker.event;

public record TaskCreatedEvent(Long taskId, boolean hasDescription, boolean hasDueDate) {

    public TaskCreatedEvent(Long taskId, boolean hasDescription) {
        this(taskId, hasDescription, false);
    }
}
