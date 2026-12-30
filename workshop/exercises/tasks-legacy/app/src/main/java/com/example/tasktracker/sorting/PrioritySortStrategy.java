package com.example.tasktracker.sorting;

import java.util.Comparator;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskPriority;
import com.example.tasktracker.priority.TaskPriorityPolicy;

@Component
public class PrioritySortStrategy implements TaskSortStrategy {

    private final TaskPriorityPolicy priorityPolicy;

    public PrioritySortStrategy(TaskPriorityPolicy priorityPolicy) {
        this.priorityPolicy = priorityPolicy;
    }

    @Override
    public TaskSortField field() {
        return TaskSortField.PRIORITY;
    }

    @Override
    public Comparator<Task> comparator(SortDirection direction) {
        Comparator<TaskPriority> priorities = direction == SortDirection.DESC ? Comparator.reverseOrder()
                : Comparator.naturalOrder();
        return Comparator.comparing((Task task) -> priorityPolicy.effective(task.getPriority()), priorities)
                .thenComparing(TaskTieBreakers.OLDEST_FIRST);
    }
}
