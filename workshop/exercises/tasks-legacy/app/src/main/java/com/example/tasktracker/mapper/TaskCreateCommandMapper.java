package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.TaskCreateCommand;
import com.example.tasktracker.web.dto.CreateTaskRequest;

@Component
public class TaskCreateCommandMapper {

    public TaskCreateCommand toCommand(CreateTaskRequest request) {
        return new TaskCreateCommand(request.title(), request.description(), request.dueDate(),
                request.priority());
    }
}
