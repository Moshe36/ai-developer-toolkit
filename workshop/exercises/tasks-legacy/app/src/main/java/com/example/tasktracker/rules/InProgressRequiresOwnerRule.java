package com.example.tasktracker.rules;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.exception.TaskInProgressException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class InProgressRequiresOwnerRule implements TaskChangeRule {

    @Override
    public void checkStatusChange(Task task, TaskStatus target) {
        // status changes are governed by other rules
    }

    @Override
    public void checkAssignment(Task task) {
        // assigning a member never removes an owner
    }

    @Override
    public void checkUnassignment(Task task) {
        if (task.getStatus() == TaskStatus.IN_PROGRESS) {
            throw new TaskInProgressException(task.getId());
        }
    }
}
