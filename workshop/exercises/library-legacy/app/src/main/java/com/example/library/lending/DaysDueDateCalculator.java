package com.example.library.lending;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Component;

@Component
public class DaysDueDateCalculator implements DueDateCalculator {

    @Override
    public Instant dueAt(Instant checkedOutAt, long loanDays) {
        return checkedOutAt.plus(loanDays, ChronoUnit.DAYS);
    }
}
