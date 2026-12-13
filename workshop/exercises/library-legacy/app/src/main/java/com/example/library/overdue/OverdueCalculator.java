package com.example.library.overdue;

import java.time.Instant;

public interface OverdueCalculator {

    boolean isOverdue(Instant dueAt, Instant now);

    long daysOverdue(Instant dueAt, Instant now);
}
