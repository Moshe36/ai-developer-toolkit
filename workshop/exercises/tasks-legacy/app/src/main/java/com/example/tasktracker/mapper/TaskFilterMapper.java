package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.TaskPriority;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.service.TaskFilter;
import com.example.tasktracker.sorting.TaskSort;

@Component
public class TaskFilterMapper {

    public TaskFilter toFilter(TaskStatus status, Long assigneeId, Boolean unassigned) {
        return toFilter(status, assigneeId, unassigned, null);
    }

    public TaskFilter toFilter(TaskStatus status, Long assigneeId, Boolean unassigned, Boolean overdue) {
        return toFilter(status, assigneeId, unassigned, overdue, null);
    }

    public TaskFilter toFilter(TaskStatus status, Long assigneeId, Boolean unassigned, Boolean overdue,
            TaskPriority priority) {
        return toFilter(status, assigneeId, unassigned, overdue, priority, null, null);
    }

    public TaskFilter toFilter(TaskStatus status, Long assigneeId, Boolean unassigned, Boolean overdue,
            TaskPriority priority, String sort, String direction) {
        return toFilter(status, assigneeId, unassigned, overdue, priority, sort, direction, null);
    }

    public TaskFilter toFilter(TaskStatus status, Long assigneeId, Boolean unassigned, Boolean overdue,
            TaskPriority priority, String sort, String direction, String search) {
        return TaskFilter.builder().status(status).assigneeId(assigneeId)
                .unassigned(Boolean.TRUE.equals(unassigned)).overdue(Boolean.TRUE.equals(overdue))
                .priority(priority).sort(TaskSort.parse(sort, direction)).search(search).build();
    }
}
