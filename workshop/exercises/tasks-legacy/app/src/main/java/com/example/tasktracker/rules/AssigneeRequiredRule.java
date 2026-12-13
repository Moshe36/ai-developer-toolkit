package com.example.tasktracker.rules;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.example.tasktracker.config.RuleProperties;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.exception.TaskNotAssignedException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class AssigneeRequiredRule implements TaskChangeRule {

    private final RuleProperties properties;

    public AssigneeRequiredRule(RuleProperties properties) {
        this.properties = properties;
    }

    @Override
    public void checkStatusChange(Task task, TaskStatus target) {
        if (task.getAssignee() == null && properties.statusesRequiringAssignee().contains(target)) {
            throw new TaskNotAssignedException(task.getId(), target);
        }
    }

    @Override
    public void checkAssignment(Task task) {
        // assigning a member never requires an existing assignee
    }
}
