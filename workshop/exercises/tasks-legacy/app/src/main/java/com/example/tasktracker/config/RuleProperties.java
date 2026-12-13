package com.example.tasktracker.config;

import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

import com.example.tasktracker.domain.TaskPriority;
import com.example.tasktracker.domain.TaskStatus;

@ConfigurationProperties(prefix = "tasktracker.rules")
public record RuleProperties(Set<TaskStatus> statusesRequiringAssignee, TaskPriority defaultPriority) {

    @ConstructorBinding
    public RuleProperties {
        statusesRequiringAssignee = statusesRequiringAssignee == null
                ? Set.of(TaskStatus.IN_PROGRESS, TaskStatus.DONE)
                : Set.copyOf(statusesRequiringAssignee);
        defaultPriority = defaultPriority == null ? TaskPriority.MEDIUM : defaultPriority;
    }

    public RuleProperties(Set<TaskStatus> statusesRequiringAssignee) {
        this(statusesRequiringAssignee, null);
    }
}