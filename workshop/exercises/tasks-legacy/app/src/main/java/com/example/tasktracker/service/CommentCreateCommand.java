package com.example.tasktracker.service;

public record CommentCreateCommand(Long taskId, Long authorId, String text) {
}
