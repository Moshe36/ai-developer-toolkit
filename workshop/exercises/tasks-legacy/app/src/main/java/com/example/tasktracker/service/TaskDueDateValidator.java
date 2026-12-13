package com.example.tasktracker.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Component;

import com.example.tasktracker.rules.TaskDueDateRuleChain;

@Component
public class TaskDueDateValidator {

    private final TaskDueDateRuleChain rules;

    public TaskDueDateValidator(TaskDueDateRuleChain rules) {
        this.rules = rules;
    }

    /** Returns the due date to store (millisecond precision, like {@code createdAt}); a past date is rejected. */
    public Instant validate(Instant dueDate) {
        rules.check(dueDate);
        return dueDate == null ? null : dueDate.truncatedTo(ChronoUnit.MILLIS);
    }
}
