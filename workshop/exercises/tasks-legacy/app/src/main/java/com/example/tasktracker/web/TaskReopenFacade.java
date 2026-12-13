package com.example.tasktracker.web;

import org.springframework.stereotype.Component;

import com.example.tasktracker.mapper.TaskReopenCommandMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.TaskReopenCommand;
import com.example.tasktracker.web.dto.TaskView;

@Component
public class TaskReopenFacade {

    private final Processor<TaskReopenCommand, TaskView> processor;
    private final TaskReopenCommandMapper mapper;

    public TaskReopenFacade(Processor<TaskReopenCommand, TaskView> processor, TaskReopenCommandMapper mapper) {
        this.processor = processor;
        this.mapper = mapper;
    }

    public TaskView reopen(Long taskId) {
        return processor.process(mapper.toCommand(taskId));
    }
}