package com.example.library.event;

import java.math.BigDecimal;

import com.example.library.constants.LateFeeConstants;
import com.example.library.domain.Loan;
import com.example.library.latefee.LateFeeHelper;
import com.example.library.latefee.LateFeeProperties;
import com.example.library.repository.LoanRepository;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Runs after {@code MemberOverdueIntegrityListener} ({@code @Order(7)}): after a return the copy's newest loan must be
 * closed with a fee between 0.00 and the configured maximum. A mismatch aborts the surrounding transaction.
 */
@Component
public class LateFeeIntegrityListener extends AbstractReturnIntegrityListener {

    private final LateFeeProperties properties;

    public LateFeeIntegrityListener(LoanRepository loans, LateFeeProperties properties) {
        super(loans);
        this.properties = properties;
    }

    @EventListener
    @Order(7)
    public void onLendingEvent(LendingEvent event) {
        if (!isReturn(event)) {
            return;
        }
        Loan loan = newestLoanOf(event);
        if (!LateFeeHelper.hasValidClosedFee(loan, properties.getMaxFee())) {
            throw new IllegalStateException(String.format(LateFeeConstants.INVALID_FEE_AFTER_RETURN_MESSAGE,
                    loan.getId(), properties.getMaxFee()));
        }
    }
}
