package com.example.tasktracker.rules;

import java.time.Instant;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.TaskStatus;

@Primary
@Component
public class SwitchingOverduePolicy implements OverduePolicy {

    private final OverduePolicyFactory factory;

    public SwitchingOverduePolicy(OverduePolicyFactory factory) {
        this.factory = factory;
    }

    @Override
    public boolean isOverdue(Instant dueDate, TaskStatus status) {
        return factory.activePolicy().isOverdue(dueDate, status);
    }
}
