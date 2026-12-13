package com.example.tasktracker.service;

import com.example.tasktracker.web.dto.TaskCountsView;

public interface TaskReportService {

    TaskCountsView taskCounts(TaskCountsQuery query);
}
