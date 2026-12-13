package com.example.library.history;

import com.example.library.event.LendingEvent;
import com.example.library.lending.LendingAction;

import org.springframework.stereotype.Component;

/** A checkout starts a new loan record. */
@Component
public class OpenLoanStrategy implements LoanRecordingStrategy {

    private final LoanHistoryService history;

    public OpenLoanStrategy(LoanHistoryService history) {
        this.history = history;
    }

    @Override
    public LendingAction handles() {
        return LendingAction.CHECKOUT;
    }

    @Override
    public void record(LendingEvent event) {
        if (event.checkedOutAt() == null || event.dueAt() == null || event.memberId() == null) {
            throw new IllegalStateException("Checkout event for copy " + event.copyId()
                    + " lacks the member, checkout time or due date needed for the loan record.");
        }
        history.open(event.copyId(), event.memberId(), event.checkedOutAt(), event.dueAt());
    }
}
