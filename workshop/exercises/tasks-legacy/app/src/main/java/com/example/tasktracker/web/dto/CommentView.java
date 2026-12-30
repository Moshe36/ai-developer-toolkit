package com.example.tasktracker.web.dto;

import java.time.Instant;

public record CommentView(Long id, Long taskId, MemberView author, String text, Instant createdAt) {
}
