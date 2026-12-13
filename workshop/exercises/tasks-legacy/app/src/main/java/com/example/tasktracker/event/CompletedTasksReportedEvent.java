package com.example.tasktracker.event;

import com.example.tasktracker.service.CompletedTasksQuery;

public record CompletedTasksReportedEvent(CompletedTasksQuery query, long totalCompleted) {
}
