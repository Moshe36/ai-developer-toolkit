package com.example.tasktracker.event;

public record CommentAddedEvent(Long commentId, Long taskId, Long authorId) {
}
