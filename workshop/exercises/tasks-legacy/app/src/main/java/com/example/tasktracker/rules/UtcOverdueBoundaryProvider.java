package com.example.tasktracker.rules;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Component;

@Component
public class UtcOverdueBoundaryProvider implements OverdueBoundaryProvider {

    private final Clock clock;

    public UtcOverdueBoundaryProvider(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Instant startOfCurrentDay() {
        return clock.instant().truncatedTo(ChronoUnit.DAYS);
    }
}
