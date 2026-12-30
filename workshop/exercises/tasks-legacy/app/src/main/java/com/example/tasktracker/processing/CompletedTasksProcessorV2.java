package com.example.tasktracker.processing;

import java.util.Objects;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.event.CompletedTasksReportedEvent;
import com.example.tasktracker.rules.CompletedTasksRuleChain;
import com.example.tasktracker.service.CompletedTasksQuery;
import com.example.tasktracker.service.CompletedTasksReportService;
import com.example.tasktracker.web.dto.CompletedDayView;
import com.example.tasktracker.web.dto.CompletedTasksView;

@Component(Constants.BeanNames.COMPLETED_TASKS_PROCESSOR_V2)
public class CompletedTasksProcessorV2 implements Processor<CompletedTasksQuery, CompletedTasksView> {

    private final ApplicationEventPublisher events;
    private final CompletedTasksReportService reportService;
    private final CompletedTasksRuleChain ruleChain;

    public CompletedTasksProcessorV2(ApplicationEventPublisher events, CompletedTasksReportService reportService,
            CompletedTasksRuleChain ruleChain) {
        this.events = events;
        this.reportService = reportService;
        this.ruleChain = ruleChain;
    }

    @Override
    public CompletedTasksView process(CompletedTasksQuery query) {
        ruleChain.check(Objects.requireNonNull(query, "query"));
        CompletedTasksView report = reportService.completedTasks(query);
        long completed = 0;
        for (CompletedDayView day : report.days()) {
            completed += day.completed();
        }
        events.publishEvent(new CompletedTasksReportedEvent(query, completed));
        return report;
    }
}
