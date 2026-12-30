package com.example.library.event;

import java.math.BigDecimal;

import com.example.library.balance.MemberBalanceService;
import com.example.library.balance.MemberBalanceUtils;
import com.example.library.constants.LostCopyConstants;
import com.example.library.domain.Loan;
import com.example.library.lending.LendingAction;
import com.example.library.repository.LoanRepository;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Runs after the loan history has been written and checked ({@code @Order(10)}): after a lost report the copy's newest
 * loan must be closed as lost with a replacement fee, and the borrower's balance must include that fee. A mismatch aborts
 * the surrounding transaction.
 */
@Component
public class LostCopyIntegrityListener {

    private final LoanRepository loans;
    private final MemberBalanceService balances;

    public LostCopyIntegrityListener(LoanRepository loans, MemberBalanceService balances) {
        this.loans = loans;
        this.balances = balances;
    }

    @EventListener
    @Order(10)
    public void onLendingEvent(LendingEvent event) {
        if (event.action() != LendingAction.LOST) {
            return;
        }
        Loan loan = loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(event.copyId()).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        String.format(LostCopyConstants.NO_LOAN_AFTER_LOST_MESSAGE, event.copyId())));
        BigDecimal fee = loan.getReplacementFee();
        if (!loan.isLost() || loan.getReturnedAt() == null || fee == null || fee.signum() <= 0) {
            throw new IllegalStateException(String.format(LostCopyConstants.LOAN_NOT_LOST_MESSAGE, loan.getId()));
        }
        BigDecimal balance = balances.balanceOf(event.memberId());
        if (!MemberBalanceUtils.covers(balance, fee)) {
            throw new IllegalStateException(String.format(LostCopyConstants.BALANCE_MISSING_REPLACEMENT_FEE_MESSAGE,
                    balance, event.memberId(), loan.getId()));
        }
    }
}
