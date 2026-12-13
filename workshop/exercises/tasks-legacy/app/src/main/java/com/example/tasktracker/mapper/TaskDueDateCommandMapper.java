package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.TaskDueDateCommand;
import com.example.tasktracker.web.dto.ChangeDueDateRequest;

@Component
public class TaskDueDateCommandMapper {

    public TaskDueDateCommand toCommand(Long taskId, ChangeDueDateRequest request) {
        return new TaskDueDateCommand(taskId, request.dueDate());
    }

    public TaskDueDateCommand toRemovalCommand(Long taskId) {
        return new TaskDueDateCommand(taskId, null);
    }
}
