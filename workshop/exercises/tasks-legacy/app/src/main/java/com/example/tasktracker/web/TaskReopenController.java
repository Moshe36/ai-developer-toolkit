package com.example.tasktracker.web;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.web.dto.TaskView;

@RestController
public class TaskReopenController {

    private final TaskReopenFacade taskReopenFacade;

    public TaskReopenController(TaskReopenFacade taskReopenFacade) {
        this.taskReopenFacade = taskReopenFacade;
    }

    @PostMapping(Constants.Routes.TASK_REOPEN)
    public TaskView reopen(@PathVariable Long id) {
        return taskReopenFacade.reopen(id);
    }
}