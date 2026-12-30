package com.example.tasktracker.rules;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.ValidationFailedException;

@Component
public class DueDateNotInPastRule implements TaskDueDateRule {

    private final Clock clock;

    public DueDateNotInPastRule(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void check(Instant dueDate) {
        if (dueDate != null && dueDate.isBefore(clock.instant())) {
            throw new ValidationFailedException("Field 'dueDate' must not be in the past.",
                    Constants.Fields.DUE_DATE);
        }
    }
}
