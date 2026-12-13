package com.example.tasktracker.rules;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.service.TaskReopenHelper;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class ReopenRequiresDoneRule implements TaskChangeRule {

    @Override
    public void checkStatusChange(Task task, TaskStatus target) {
        // moving a task to another status is governed by the other rules
    }

    @Override
    public void checkAssignment(Task task) {
        // reopening does not touch the assignee
    }

    @Override
    public void checkReopen(Task task) {
        TaskReopenHelper.requireReopenable(task);
    }
}