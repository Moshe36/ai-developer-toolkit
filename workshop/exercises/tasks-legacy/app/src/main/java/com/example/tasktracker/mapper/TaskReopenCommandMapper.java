package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.TaskReopenCommand;

@Component
public class TaskReopenCommandMapper extends AbstractTaskIdCommandMapper<TaskReopenCommand> {

    @Override
    protected TaskReopenCommand create(Long taskId) {
        return new TaskReopenCommand(taskId);
    }
}
