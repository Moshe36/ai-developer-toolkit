package com.example.tasktracker.sorting;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

@Component
public class TaskSortStrategyRegistry {

    private final Map<TaskSortField, TaskSortStrategy> strategies = new EnumMap<>(TaskSortField.class);

    public TaskSortStrategyRegistry(List<TaskSortStrategy> available) {
        available.forEach(strategy -> strategies.put(strategy.field(), strategy));
    }

    public TaskSortStrategy require(TaskSortField field) {
        TaskSortStrategy strategy = strategies.get(field);
        if (strategy == null) {
            throw new IllegalStateException("No sort strategy registered for " + field);
        }
        return strategy;
    }
}
