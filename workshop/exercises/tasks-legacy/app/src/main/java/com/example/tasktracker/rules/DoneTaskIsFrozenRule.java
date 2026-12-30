package com.example.tasktracker.rules;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.exception.TaskAlreadyDoneException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DoneTaskIsFrozenRule implements TaskChangeRule {

    @Override
    public void checkStatusChange(Task task, TaskStatus target) {
        rejectIfDone(task);
    }

    @Override
    public void checkAssignment(Task task) {
        rejectIfDone(task);
    }

    @Override
    public void checkUnassignment(Task task) {
        rejectIfDone(task);
    }

    @Override
    public void checkTitleChange(Task task) {
        rejectIfDone(task);
    }

    @Override
    public void checkDueDateChange(Task task) {
        rejectIfDone(task);
    }

    @Override
    public void checkDescriptionChange(Task task) {
        rejectIfDone(task);
    }

    @Override
    public void checkPriorityChange(Task task) {
        rejectIfDone(task);
    }

    private void rejectIfDone(Task task) {
        if (task.getStatus() == TaskStatus.DONE) {
            throw new TaskAlreadyDoneException(task.getId());
        }
    }
}
