package com.example.tasktracker.adapter.out;

import org.springframework.stereotype.Component;

import com.example.tasktracker.port.out.TaskDescriptionPort;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.TaskView;

@Component
public class TaskServiceDescriptionAdapter implements TaskDescriptionPort {

    private final TaskService taskService;

    public TaskServiceDescriptionAdapter(TaskService taskService) {
        this.taskService = taskService;
    }

    @Override
    public TaskView changeDescription(Long taskId, String description) {
        return taskService.changeDescription(taskId, description);
    }
}
