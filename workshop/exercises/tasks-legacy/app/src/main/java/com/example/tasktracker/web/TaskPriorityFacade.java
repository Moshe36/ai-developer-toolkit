package com.example.tasktracker.web;

import org.springframework.stereotype.Component;

import com.example.tasktracker.mapper.TaskPriorityCommandMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.TaskPriorityCommand;
import com.example.tasktracker.service.TaskPriorityValidator;
import com.example.tasktracker.web.dto.ChangePriorityRequest;
import com.example.tasktracker.web.dto.TaskView;

@Component
public class TaskPriorityFacade {

    private final Processor<TaskPriorityCommand, TaskView> processor;
    private final TaskPriorityCommandMapper mapper;

    public TaskPriorityFacade(Processor<TaskPriorityCommand, TaskView> processor, TaskPriorityCommandMapper mapper) {
        this.processor = processor;
        this.mapper = mapper;
    }

    public TaskView changePriority(Long taskId, ChangePriorityRequest request) {
        TaskPriorityValidator.validate(request.priority());
        return processor.process(mapper.toCommand(taskId, request));
    }
}