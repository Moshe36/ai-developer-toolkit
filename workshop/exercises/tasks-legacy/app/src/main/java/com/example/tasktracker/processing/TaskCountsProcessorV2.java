package com.example.tasktracker.processing;

import java.util.Objects;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.event.TaskCountsReportedEvent;
import com.example.tasktracker.service.TaskCountsQuery;
import com.example.tasktracker.service.TaskReportService;
import com.example.tasktracker.web.dto.TaskCountsView;

@Component(Constants.BeanNames.TASK_COUNTS_PROCESSOR_V2)
public class TaskCountsProcessorV2 implements Processor<TaskCountsQuery, TaskCountsView> {

    private final ApplicationEventPublisher events;
    private final TaskReportService reportService;

    public TaskCountsProcessorV2(ApplicationEventPublisher events, TaskReportService reportService) {
        this.events = events;
        this.reportService = reportService;
    }

    @Override
    public TaskCountsView process(TaskCountsQuery query) {
        TaskCountsView report = reportService.taskCounts(Objects.requireNonNull(query, "query"));
        long totalTasks = 0;
        for (Long count : report.byStatus().values()) {
            totalTasks += count;
        }
        events.publishEvent(new TaskCountsReportedEvent(query, totalTasks));
        return report;
    }
}
