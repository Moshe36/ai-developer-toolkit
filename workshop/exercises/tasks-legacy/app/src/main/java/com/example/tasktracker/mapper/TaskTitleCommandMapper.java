package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.TaskTitleCommand;
import com.example.tasktracker.web.dto.ChangeTitleRequest;

@Component
public class TaskTitleCommandMapper {

    public TaskTitleCommand toCommand(Long taskId, ChangeTitleRequest request) {
        return new TaskTitleCommand(taskId, request.title());
    }
}
