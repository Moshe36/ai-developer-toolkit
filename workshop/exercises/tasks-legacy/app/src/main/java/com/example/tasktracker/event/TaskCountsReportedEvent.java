package com.example.tasktracker.event;

import com.example.tasktracker.service.TaskCountsQuery;

public record TaskCountsReportedEvent(TaskCountsQuery query, long totalTasks) {
}
