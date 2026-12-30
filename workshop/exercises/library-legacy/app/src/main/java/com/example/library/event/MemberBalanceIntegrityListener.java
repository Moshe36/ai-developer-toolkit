package com.example.library.event;

import java.math.BigDecimal;

import com.example.library.balance.MemberBalanceService;
import com.example.library.constants.LateFeeConstants;
import com.example.library.domain.Loan;
import com.example.library.latefee.LateFeeHelper;
import com.example.library.repository.LoanRepository;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Runs after {@code LateFeeIntegrityListener} ({@code @Order(7)}): after a return the member's outstanding balance
 * must include the fee of the loan just closed. A mismatch aborts the surrounding transaction.
 */
@Component
public class MemberBalanceIntegrityListener extends AbstractReturnIntegrityListener {

    private final MemberBalanceService balances;

    public MemberBalanceIntegrityListener(LoanRepository loans, MemberBalanceService balances) {
        super(loans);
        this.balances = balances;
    }

    @EventListener
    @Order(8)
    public void onLendingEvent(LendingEvent event) {
        if (!isReturn(event)) {
            return;
        }
        Loan loan = newestLoanOf(event);
        BigDecimal fee = loan.getLateFee();
        BigDecimal balance = balances.balanceOf(event.memberId());
        if (!LateFeeHelper.balanceIncludes(balance, fee)) {
            throw new IllegalStateException(String.format(LateFeeConstants.BALANCE_MISSING_FEE_MESSAGE, balance,
                    event.memberId(), loan.getId()));
        }
    }
}
