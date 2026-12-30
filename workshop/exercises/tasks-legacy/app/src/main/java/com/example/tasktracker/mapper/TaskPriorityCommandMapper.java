package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.TaskPriorityCommand;
import com.example.tasktracker.web.dto.ChangePriorityRequest;

@Component
public class TaskPriorityCommandMapper {

    public TaskPriorityCommand toCommand(Long taskId, ChangePriorityRequest request) {
        return new TaskPriorityCommand(taskId, request.priority());
    }
}