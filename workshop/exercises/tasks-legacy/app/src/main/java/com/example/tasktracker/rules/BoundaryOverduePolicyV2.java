package com.example.tasktracker.rules;

import java.time.Instant;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.TaskStatus;

@Component(Constants.BeanNames.OVERDUE_POLICY_V2)
public class BoundaryOverduePolicyV2 implements OverduePolicy {

    private final OverdueBoundaryProvider boundaryProvider;

    public BoundaryOverduePolicyV2(OverdueBoundaryProvider boundaryProvider) {
        this.boundaryProvider = boundaryProvider;
    }

    @Override
    public boolean isOverdue(Instant dueDate, TaskStatus status) {
        if (status == TaskStatus.DONE) {
            return false;
        }
        return dueDate != null && dueDate.isBefore(boundaryProvider.startOfCurrentDay());
    }
}
