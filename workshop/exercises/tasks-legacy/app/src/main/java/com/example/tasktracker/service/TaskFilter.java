package com.example.tasktracker.service;

import com.example.tasktracker.domain.TaskPriority;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.sorting.TaskSort;

public record TaskFilter(TaskStatus status, Long assigneeId, boolean unassigned, boolean overdue,
        TaskPriority priority, TaskSort sort, String search) {

    public TaskFilter {
        sort = sort == null ? TaskSort.DEFAULT : sort;
        search = search == null || search.isBlank() ? null : search;
    }

    public TaskFilter(TaskStatus status, Long assigneeId, boolean unassigned, boolean overdue,
            TaskPriority priority, TaskSort sort) {
        this(status, assigneeId, unassigned, overdue, priority, sort, null);
    }

    public TaskFilter(TaskStatus status, Long assigneeId, boolean unassigned, boolean overdue,
            TaskPriority priority) {
        this(status, assigneeId, unassigned, overdue, priority, null);
    }

    public TaskFilter(TaskStatus status, Long assigneeId, boolean unassigned, boolean overdue) {
        this(status, assigneeId, unassigned, overdue, null);
    }

    public TaskFilter(TaskStatus status, Long assigneeId, boolean unassigned) {
        this(status, assigneeId, unassigned, false, null);
    }

    public TaskFilter(TaskStatus status, Long assigneeId) {
        this(status, assigneeId, false, false, null);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private TaskStatus status;
        private Long assigneeId;
        private boolean unassigned;
        private boolean overdue;
        private TaskPriority priority;
        private TaskSort sort;
        private String search;

        private Builder() {
        }

        public Builder status(TaskStatus status) {
            this.status = status;
            return this;
        }

        public Builder assigneeId(Long assigneeId) {
            this.assigneeId = assigneeId;
            return this;
        }

        public Builder unassigned(boolean unassigned) {
            this.unassigned = unassigned;
            return this;
        }

        public Builder overdue(boolean overdue) {
            this.overdue = overdue;
            return this;
        }

        public Builder priority(TaskPriority priority) {
            this.priority = priority;
            return this;
        }

        public Builder sort(TaskSort sort) {
            this.sort = sort;
            return this;
        }

        public Builder search(String search) {
            this.search = search;
            return this;
        }

        public TaskFilter build() {
            return new TaskFilter(status, assigneeId, unassigned, overdue, priority, sort, search);
        }
    }
}
