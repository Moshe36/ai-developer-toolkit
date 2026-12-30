package com.example.tasktracker.service;

import java.time.LocalDate;

public record CompletedTasksQuery(LocalDate start, LocalDate end, Long assigneeId) {
}
