package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.service.TaskCreateCommand;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.TaskView;

@Component(Constants.BeanNames.TASK_CREATE_PROCESSOR)
public class TaskCreateProcessor implements Processor<TaskCreateCommand, TaskView> {

    private final TaskService taskService;

    public TaskCreateProcessor(TaskService taskService) {
        this.taskService = taskService;
    }

    @Override
    public TaskView process(TaskCreateCommand command) {
        return taskService.create(command.title(), command.description(), command.dueDate(), command.priority());
    }
}