package com.example.library.event;

import com.example.library.constants.LateFeeConstants;
import com.example.library.domain.Loan;
import com.example.library.lending.LendingAction;
import com.example.library.repository.LoanRepository;

/** Shared plumbing for listeners that verify the state of the newest loan after a RETURN. */
public abstract class AbstractReturnIntegrityListener {

    private final LoanRepository loans;

    protected AbstractReturnIntegrityListener(LoanRepository loans) {
        this.loans = loans;
    }

    protected final boolean isReturn(LendingEvent event) {
        return event.action() == LendingAction.RETURN;
    }

    protected final Loan newestLoanOf(LendingEvent event) {
        return loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(event.copyId()).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        String.format(LateFeeConstants.NO_LOAN_AFTER_RETURN_MESSAGE, event.copyId())));
    }
}
