package com.example.tasktracker.processing;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.event.TaskCountsReportedEvent;
import com.example.tasktracker.service.TaskCountsQuery;
import com.example.tasktracker.service.TaskReportService;
import com.example.tasktracker.web.dto.TaskCountsView;

@Component(Constants.BeanNames.TASK_COUNTS_PROCESSOR)
public class TaskCountsProcessor implements Processor<TaskCountsQuery, TaskCountsView> {

    private final TaskReportService reportService;
    private final ApplicationEventPublisher events;

    public TaskCountsProcessor(TaskReportService reportService, ApplicationEventPublisher events) {
        this.reportService = reportService;
        this.events = events;
    }

    @Override
    public TaskCountsView process(TaskCountsQuery query) {
        TaskCountsView view = reportService.taskCounts(query);
        long total = view.byStatus().values().stream().mapToLong(Long::longValue).sum();
        events.publishEvent(new TaskCountsReportedEvent(query, total));
        return view;
    }
}
