package com.example.library.history;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import com.example.library.event.LendingEvent;
import com.example.library.lending.LendingAction;

import org.springframework.stereotype.Component;

/** A return completes the open loan record of the copy; no new record is created. */
@Component
public class CompleteLoanStrategy implements LoanRecordingStrategy {

    private final LoanHistoryService history;
    private final Clock clock;

    public CompleteLoanStrategy(LoanHistoryService history, Clock clock) {
        this.history = history;
        this.clock = clock;
    }

    @Override
    public LendingAction handles() {
        return LendingAction.RETURN;
    }

    @Override
    public void record(LendingEvent event) {
        history.close(event.copyId(), Instant.now(clock).truncatedTo(ChronoUnit.SECONDS), event.condition());
    }
}
