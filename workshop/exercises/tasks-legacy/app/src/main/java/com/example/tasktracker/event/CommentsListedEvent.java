package com.example.tasktracker.event;

public record CommentsListedEvent(Long taskId, int count) {
}
