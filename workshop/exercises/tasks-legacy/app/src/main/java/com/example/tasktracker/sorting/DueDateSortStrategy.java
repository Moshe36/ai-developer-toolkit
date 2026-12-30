package com.example.tasktracker.sorting;

import java.time.Instant;
import java.util.Comparator;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Task;

@Component
public class DueDateSortStrategy implements TaskSortStrategy {

    @Override
    public TaskSortField field() {
        return TaskSortField.DUE_DATE;
    }

    @Override
    public Comparator<Task> comparator(SortDirection direction) {
        Comparator<Instant> dates = direction == SortDirection.DESC ? Comparator.reverseOrder()
                : Comparator.naturalOrder();
        return Comparator.comparing(Task::getDueDate, Comparator.nullsLast(dates))
                .thenComparing(TaskTieBreakers.OLDEST_FIRST);
    }
}
