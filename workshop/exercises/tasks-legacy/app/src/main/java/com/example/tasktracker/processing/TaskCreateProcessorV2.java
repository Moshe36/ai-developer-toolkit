package com.example.tasktracker.processing;

import java.time.Instant;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.rules.TaskDescriptionRuleChain;
import com.example.tasktracker.rules.TaskDueDateRuleChain;
import com.example.tasktracker.service.TaskCreateCommand;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.TaskView;

@Component(Constants.BeanNames.TASK_CREATE_PROCESSOR_V2)
public class TaskCreateProcessorV2 implements Processor<TaskCreateCommand, TaskView> {

    private final TaskDescriptionRuleChain descriptionRules;
    private final TaskDueDateRuleChain dueDateRules;
    private final TaskService taskService;

    public TaskCreateProcessorV2(TaskDescriptionRuleChain descriptionRules, TaskDueDateRuleChain dueDateRules,
            TaskService taskService) {
        this.descriptionRules = descriptionRules;
        this.dueDateRules = dueDateRules;
        this.taskService = taskService;
    }

    @Override
    public TaskView process(TaskCreateCommand command) {
        String description = descriptionRules.check(command.description());
        Instant dueDate = dueDateRules.check(command.dueDate());
        return taskService.create(command.title(), description, dueDate, command.priority());
    }
}
