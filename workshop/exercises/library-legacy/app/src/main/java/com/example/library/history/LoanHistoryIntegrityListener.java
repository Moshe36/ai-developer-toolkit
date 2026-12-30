package com.example.library.history;

import com.example.library.domain.Loan;
import com.example.library.event.LendingEvent;
import com.example.library.repository.LoanRepository;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Last link of the lending event chain ({@code @Order(4)}): once {@link LoanHistoryListener} has written the history,
 * checks that it matches the event. After a checkout or renewal the copy has exactly the open loan of the borrowing member with
 * the event's due date; after a return it has no open loan. A mismatch aborts the surrounding transaction.
 */
@Component
public class LoanHistoryIntegrityListener {

    private final LoanRepository loans;

    public LoanHistoryIntegrityListener(LoanRepository loans) {
        this.loans = loans;
    }

    @EventListener
    @Order(4)
    public void onLendingEvent(LendingEvent event) {
        switch (event.action()) {
            case CHECKOUT, RENEW -> verifyOpenLoan(event);
            case RETURN, LOST -> verifyNoOpenLoan(event);
            case RETIRE -> {
                // retiring never touches the history
            }
        }
    }

    private void verifyOpenLoan(LendingEvent event) {
        Loan open = loans.findByCopyIdAndReturnedAtIsNull(event.copyId()).orElseThrow(() -> new IllegalStateException(
                "Loan history has no open record for copy " + event.copyId() + " after " + event.action()));
        if (!open.getMemberId().equals(event.memberId()) || !open.getDueAt().equals(event.dueAt())) {
            throw new IllegalStateException("Open loan record of copy " + event.copyId()
                    + " does not match the " + event.action() + " event.");
        }
    }

    private void verifyNoOpenLoan(LendingEvent event) {
        if (loans.findByCopyIdAndReturnedAtIsNull(event.copyId()).isPresent()) {
            throw new IllegalStateException(
                    "Copy " + event.copyId() + " still has an open loan record after " + event.action());
        }
    }
}
