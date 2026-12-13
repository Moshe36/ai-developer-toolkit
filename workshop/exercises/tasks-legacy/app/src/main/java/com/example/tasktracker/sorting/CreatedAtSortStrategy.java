package com.example.tasktracker.sorting;

import java.util.Comparator;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Task;

@Component
public class CreatedAtSortStrategy implements TaskSortStrategy {

    @Override
    public TaskSortField field() {
        return TaskSortField.CREATED_AT;
    }

    @Override
    public Comparator<Task> comparator(SortDirection direction) {
        return direction == SortDirection.DESC
                ? Comparator.comparing(Task::getCreatedAt, Comparator.<java.time.Instant>reverseOrder())
                        .thenComparing(TaskTieBreakers.ID_DESCENDING)
                : TaskTieBreakers.OLDEST_FIRST;
    }
}
