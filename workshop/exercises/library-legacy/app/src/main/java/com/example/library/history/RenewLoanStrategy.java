package com.example.library.history;

import com.example.library.event.LendingEvent;
import com.example.library.lending.LendingAction;

import org.springframework.stereotype.Component;

/** A renewal moves the due date of the open loan record of the copy; no new record is created. */
@Component
public class RenewLoanStrategy implements LoanRecordingStrategy {

    private final LoanHistoryService history;

    public RenewLoanStrategy(LoanHistoryService history) {
        this.history = history;
    }

    @Override
    public LendingAction handles() {
        return LendingAction.RENEW;
    }

    @Override
    public void record(LendingEvent event) {
        if (event.dueAt() == null) {
            throw new IllegalStateException(
                    "Renewal event for copy " + event.copyId() + " lacks the due date needed for the loan record.");
        }
        history.extend(event.copyId(), event.dueAt());
    }
}