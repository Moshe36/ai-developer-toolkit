package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.TaskDescriptionCommand;
import com.example.tasktracker.web.dto.ChangeDescriptionRequest;

@Component
public class TaskDescriptionCommandMapper {

    public TaskDescriptionCommand toCommand(Long taskId, ChangeDescriptionRequest request) {
        return new TaskDescriptionCommand(taskId, request.description());
    }
}