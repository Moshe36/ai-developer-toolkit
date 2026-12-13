package com.example.tasktracker.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.web.dto.CompletedTasksView;

@RestController
public class CompletedTasksController {

    private final CompletedTasksFacade completedTasksFacade;

    public CompletedTasksController(CompletedTasksFacade completedTasksFacade) {
        this.completedTasksFacade = completedTasksFacade;
    }

    @GetMapping(Constants.Routes.COMPLETED_TASKS_REPORT)
    public CompletedTasksView completedTasks(
            @RequestParam(name = Constants.Fields.START, required = false) String start,
            @RequestParam(name = Constants.Fields.END, required = false) String end,
            @RequestParam(name = Constants.Fields.ASSIGNEE_ID, required = false) Long assigneeId) {
        return completedTasksFacade.completedTasks(start, end, assigneeId);
    }
}
