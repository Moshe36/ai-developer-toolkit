package com.example.tasktracker.processing;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.event.TaskSearchedEvent;
import com.example.tasktracker.rules.TaskFilterRuleChain;
import com.example.tasktracker.service.TaskFilter;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.TaskView;

@Component(Constants.BeanNames.TASK_SEARCH_PROCESSOR_V2)
public class TaskSearchProcessorV2 implements Processor<TaskFilter, List<TaskView>> {

    private final TaskFilterRuleChain filterRules;
    private final TaskService taskService;
    private final ApplicationEventPublisher events;

    public TaskSearchProcessorV2(TaskFilterRuleChain filterRules, TaskService taskService,
            ApplicationEventPublisher events) {
        this.filterRules = filterRules;
        this.taskService = taskService;
        this.events = events;
    }

    @Override
    public List<TaskView> process(TaskFilter filter) {
        List<TaskView> found = taskService.search(filterRules.check(filter));
        events.publishEvent(new TaskSearchedEvent(filter, found.size()));
        return found;
    }
}
