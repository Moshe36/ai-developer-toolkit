package com.example.tasktracker.service;

import java.util.List;

import org.springframework.data.domain.Sort;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.repository.TaskRepository;

enum TaskQueryPlan {

    ALL(false, false, false) {
        @Override
        List<Task> find(TaskRepository repository, TaskFilter filter, Sort sort) {
            return repository.findAll(sort);
        }
    },
    BY_STATUS(false, true, false) {
        @Override
        List<Task> find(TaskRepository repository, TaskFilter filter, Sort sort) {
            return repository.findByStatus(filter.status(), sort);
        }
    },
    BY_ASSIGNEE(true, false, false) {
        @Override
        List<Task> find(TaskRepository repository, TaskFilter filter, Sort sort) {
            return repository.findByAssigneeId(filter.assigneeId(), sort);
        }
    },
    BY_ASSIGNEE_AND_STATUS(true, true, false) {
        @Override
        List<Task> find(TaskRepository repository, TaskFilter filter, Sort sort) {
            return repository.findByAssigneeIdAndStatus(filter.assigneeId(), filter.status(), sort);
        }
    },
    UNASSIGNED(false, false, true) {
        @Override
        List<Task> find(TaskRepository repository, TaskFilter filter, Sort sort) {
            return repository.findByAssigneeIsNull(sort);
        }
    },
    UNASSIGNED_AND_STATUS(false, true, true) {
        @Override
        List<Task> find(TaskRepository repository, TaskFilter filter, Sort sort) {
            return repository.findByAssigneeIsNullAndStatus(filter.status(), sort);
        }
    };

    private final boolean needsAssignee;
    private final boolean needsStatus;
    private final boolean needsUnassigned;

    TaskQueryPlan(boolean needsAssignee, boolean needsStatus, boolean needsUnassigned) {
        this.needsAssignee = needsAssignee;
        this.needsStatus = needsStatus;
        this.needsUnassigned = needsUnassigned;
    }

    boolean needsAssignee() {
        return needsAssignee;
    }

    abstract List<Task> find(TaskRepository repository, TaskFilter filter, Sort sort);

    static TaskQueryPlan of(TaskFilter filter) {
        TaskFilterValidator.validate(filter);
        boolean assignee = filter.assigneeId() != null;
        boolean unassigned = filter.unassigned();
        boolean status = filter.status() != null;
        for (TaskQueryPlan plan : values()) {
            if (plan.needsAssignee == assignee && plan.needsStatus == status
                    && plan.needsUnassigned == unassigned) {
                return plan;
            }
        }
        throw new IllegalStateException("No query plan for filter " + filter);
    }
}
