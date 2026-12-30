package com.example.tasktracker.web.dto;

import java.util.Map;

import com.example.tasktracker.domain.TaskStatus;

public record TaskCountsView(Map<TaskStatus, Long> byStatus, long unassigned, long overdue) {
}
