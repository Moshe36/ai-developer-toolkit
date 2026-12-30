package com.example.tasktracker.processing;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.event.CompletedTasksReportedEvent;
import com.example.tasktracker.rules.CompletedTasksRuleChain;
import com.example.tasktracker.service.CompletedTasksQuery;
import com.example.tasktracker.service.CompletedTasksReportService;
import com.example.tasktracker.web.dto.CompletedTasksView;

@Component(Constants.BeanNames.COMPLETED_TASKS_PROCESSOR)
public class CompletedTasksProcessor implements Processor<CompletedTasksQuery, CompletedTasksView> {

    private final CompletedTasksRuleChain ruleChain;
    private final CompletedTasksReportService reportService;
    private final ApplicationEventPublisher events;

    public CompletedTasksProcessor(CompletedTasksRuleChain ruleChain, CompletedTasksReportService reportService,
            ApplicationEventPublisher events) {
        this.ruleChain = ruleChain;
        this.reportService = reportService;
        this.events = events;
    }

    @Override
    public CompletedTasksView process(CompletedTasksQuery query) {
        CompletedTasksView view = reportService.completedTasks(ruleChain.check(query));
        events.publishEvent(new CompletedTasksReportedEvent(query, view.total()));
        return view;
    }
}
