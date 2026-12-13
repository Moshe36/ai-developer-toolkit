package com.example.library.overdue;

import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Component;

@Component
public class FullDaysOverdueCalculator implements OverdueCalculator {

    @Override
    public boolean isOverdue(Instant dueAt, Instant now) {
        return dueAt != null && dueAt.isBefore(now);
    }

    @Override
    public long daysOverdue(Instant dueAt, Instant now) {
        if (!isOverdue(dueAt, now)) {
            return 0;
        }
        return Duration.between(dueAt, now).toDays();
    }
}
