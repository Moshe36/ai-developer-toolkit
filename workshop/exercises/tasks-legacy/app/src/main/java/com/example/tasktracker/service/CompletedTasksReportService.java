package com.example.tasktracker.service;

import com.example.tasktracker.web.dto.CompletedTasksView;

public interface CompletedTasksReportService {

    CompletedTasksView completedTasks(CompletedTasksQuery query);
}
