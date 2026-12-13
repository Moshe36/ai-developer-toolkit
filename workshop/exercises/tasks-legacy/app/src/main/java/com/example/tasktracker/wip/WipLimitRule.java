package com.example.tasktracker.wip;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.example.tasktracker.rules.TaskChangeRule;
import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 30)
public class WipLimitRule implements TaskChangeRule {

    private final MemberWipLimitResolver limits;
    private final InProgressCounter counter;
    private final MemberCapacityLock capacityLock;

    public WipLimitRule(MemberWipLimitResolver limits, InProgressCounter counter, MemberCapacityLock capacityLock) {
        this.limits = limits;
        this.counter = counter;
        this.capacityLock = capacityLock;
    }

    @Override
    public void checkStatusChange(Task task, TaskStatus target) {
        if (target != TaskStatus.IN_PROGRESS || task.getStatus() == TaskStatus.IN_PROGRESS
                || task.getAssignee() == null) {
            return;
        }
        requireCapacity(task.getAssignee().getId());
    }

    @Override
    public void checkAssignment(Task task) {
        // who receives the task is checked in checkReassignment
    }

    @Override
    public void checkReassignment(Task task, Member newAssignee) {
        if (task.getStatus() != TaskStatus.IN_PROGRESS) {
            return;
        }
        Member current = task.getAssignee();
        if (current != null && current.getId().equals(newAssignee.getId())) {
            return;
        }
        requireCapacity(newAssignee.getId());
    }

    private void requireCapacity(Long memberId) {
        capacityLock.acquire(memberId);
        int limit = limits.limitOf(memberId);
        if (counter.countInProgress(memberId) >= limit) {
            throw new WipLimitReachedException(memberId, limit);
        }
    }
}