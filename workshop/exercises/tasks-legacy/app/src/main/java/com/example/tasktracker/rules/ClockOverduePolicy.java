package com.example.tasktracker.rules;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.TaskStatus;

@Component(Constants.BeanNames.OVERDUE_POLICY)
public class ClockOverduePolicy implements OverduePolicy {

    private final Clock clock;

    public ClockOverduePolicy(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean isOverdue(Instant dueDate, TaskStatus status) {
        if (dueDate == null || status == TaskStatus.DONE) {
            return false;
        }
        Instant startOfToday = clock.instant().truncatedTo(ChronoUnit.DAYS);
        return dueDate.isBefore(startOfToday);
    }
}
