package com.example.tasktracker.web.dto;

import java.time.Instant;

public record ChangeDueDateRequest(Instant dueDate) {
}
