package com.example.tasktracker.priority;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.RuleProperties;
import com.example.tasktracker.domain.TaskPriority;

@Component
public class ConfiguredTaskPriorityPolicy implements TaskPriorityPolicy {

    private static final TaskPriority LEGACY = TaskPriority.valueOf(Constants.Priorities.LEGACY);

    private final RuleProperties properties;

    public ConfiguredTaskPriorityPolicy(RuleProperties properties) {
        this.properties = properties;
    }

    @Override
    public TaskPriority resolveForCreation(TaskPriority requested) {
        return requested != null ? requested : properties.defaultPriority();
    }

    @Override
    public TaskPriority effective(TaskPriority stored) {
        return stored != null ? stored : LEGACY;
    }
}