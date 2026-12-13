package com.example.library.event;

import com.example.library.constants.ConditionConstants;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyCondition;
import com.example.library.domain.Loan;
import com.example.library.repository.CopyRepository;
import com.example.library.repository.LoanRepository;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Runs after {@code LostCopyIntegrityListener} ({@code @Order(10)}): after a return the newest loan of the copy and the
 * copy itself must both carry the condition the return recorded. A mismatch aborts the surrounding transaction.
 */
@Component
public class ConditionIntegrityListener extends AbstractReturnIntegrityListener {

    private final CopyRepository copies;

    public ConditionIntegrityListener(LoanRepository loans, CopyRepository copies) {
        super(loans);
        this.copies = copies;
    }

    @EventListener
    @Order(11)
    public void onLendingEvent(LendingEvent event) {
        if (!isReturn(event)) {
            return;
        }
        CopyCondition expected = event.condition() == null ? ConditionConstants.DEFAULT_CONDITION : event.condition();
        Loan loan = newestLoanOf(event);
        if (loan.getCondition() != expected) {
            throw new IllegalStateException(String.format(ConditionConstants.LOAN_CONDITION_MISMATCH_MESSAGE,
                    loan.getId(), event.copyId(), loan.getCondition(), expected));
        }
        Copy copy = copies.findById(event.copyId()).orElseThrow(
                () -> new IllegalStateException("Copy " + event.copyId() + " is missing after its return."));
        if (copy.getCondition() != expected) {
            throw new IllegalStateException(String.format(ConditionConstants.COPY_CONDITION_MISMATCH_MESSAGE,
                    copy.getId(), copy.getCondition(), expected));
        }
    }
}
