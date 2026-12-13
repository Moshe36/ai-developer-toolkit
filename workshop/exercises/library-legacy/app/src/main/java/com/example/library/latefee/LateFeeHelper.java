package com.example.library.latefee;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.library.constants.LateFeeConstants;
import com.example.library.domain.Loan;

/** Loan-level late fee steps shared by the history service and the integrity listeners. */
public final class LateFeeHelper {

    private LateFeeHelper() {
    }

    /** Marks the loan returned and records its fee, which never changes afterwards. */
    public static Loan settle(Loan loan, Instant returnedAt, LateFeeCalculator calculator) {
        loan.setReturnedAt(returnedAt);
        loan.setLateFee(calculator.calculate(loan.getDueAt(), returnedAt));
        return loan;
    }

    /** Closes the loan as lost: no late fee, the replacement fee recorded, and the loan flagged; never changed again. */
    public static Loan settleLost(Loan loan, Instant reportedAt, BigDecimal replacementFee) {
        loan.setReturnedAt(reportedAt);
        loan.setLateFee(LateFeeConstants.NO_FEE);
        loan.setLost(true);
        loan.setReplacementFee(LateFeeUtils.roundFee(replacementFee));
        return loan;
    }

    /** A closed loan must carry a fee within the configured bounds. */
    public static boolean hasValidClosedFee(Loan loan, BigDecimal maxFee) {
        return loan.getReturnedAt() != null && LateFeeUtils.isWithinBounds(loan.getLateFee(), maxFee);
    }

    /** The member's balance must include the fee of the loan just closed. */
    public static boolean balanceIncludes(BigDecimal balance, BigDecimal fee) {
        return com.example.library.balance.MemberBalanceUtils.covers(balance, fee);
    }
}
