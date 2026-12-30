package com.example.tasktracker.sorting;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.priority.TaskPriorityPolicy;

@Component
public class TaskSorter {

    private final TaskSortStrategyRegistry registry;

    public TaskSorter(TaskSortStrategyRegistry registry) {
        this.registry = registry;
    }

    public static TaskSorter withDefaults(TaskPriorityPolicy priorityPolicy) {
        return new TaskSorter(new TaskSortStrategyRegistry(List.of(new DueDateSortStrategy(),
                new PrioritySortStrategy(priorityPolicy), new CreatedAtSortStrategy())));
    }

    public List<Task> sort(List<Task> tasks, TaskSort sort) {
        TaskSort effective = sort == null ? TaskSort.DEFAULT : sort;
        return tasks.stream().sorted(registry.require(effective.field()).comparator(effective.direction()))
                .toList();
    }
}
