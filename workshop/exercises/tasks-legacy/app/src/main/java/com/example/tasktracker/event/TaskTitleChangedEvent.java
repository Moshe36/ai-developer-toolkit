package com.example.tasktracker.event;

public record TaskTitleChangedEvent(Long taskId, String previousTitle, String newTitle) {
}
