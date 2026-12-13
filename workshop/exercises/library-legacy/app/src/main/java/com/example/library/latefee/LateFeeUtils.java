package com.example.library.latefee;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;

import com.example.library.constants.LateFeeConstants;
import com.example.library.domain.Loan;

/** Static fee arithmetic shared by the calculators, mappers, balance code and integrity listeners. */
public final class LateFeeUtils {

    private LateFeeUtils() {
    }

    /** Rounds a computed fee to the stored scale. */
    public static BigDecimal roundFee(BigDecimal fee) {
        return fee.setScale(LateFeeConstants.FEE_SCALE, RoundingMode.HALF_UP);
    }

    /** Fixes the scale of an already exact amount (a sum of stored fees) without rounding. */
    public static BigDecimal exactScale(BigDecimal amount) {
        return amount.setScale(LateFeeConstants.FEE_SCALE);
    }

    /** Rate times full days, capped at the maximum and rounded to the fee scale. */
    public static BigDecimal capped(BigDecimal ratePerDay, long fullDays, BigDecimal maxFee) {
        return roundFee(ratePerDay.multiply(BigDecimal.valueOf(fullDays)).min(maxFee));
    }

    /** Null while on loan; loans returned before late fees existed have no stored fee and show 0.00. */
    public static BigDecimal displayFee(Loan loan) {
        if (loan.getLateFee() != null) {
            return loan.getLateFee();
        }
        return loan.getReturnedAt() == null ? null : LateFeeConstants.NO_FEE;
    }

    /** True when the fee is present and between zero and the maximum inclusive. */
    public static boolean isWithinBounds(BigDecimal fee, BigDecimal maxFee) {
        return fee != null && fee.signum() >= 0 && fee.compareTo(maxFee) <= 0;
    }

    /** The late fee plus the replacement fee of the loan; a fee that is not stored adds nothing. */
    public static BigDecimal chargesOf(Loan loan) {
        BigDecimal total = LateFeeConstants.NO_FEE;
        if (loan.getLateFee() != null) {
            total = total.add(loan.getLateFee());
        }
        if (loan.getReplacementFee() != null) {
            total = total.add(loan.getReplacementFee());
        }
        return exactScale(total);
    }

    /** Sum of the stored charges (late and replacement fees); loans without a fee add nothing. */
    public static BigDecimal sumFees(Collection<Loan> loans) {
        BigDecimal total = LateFeeConstants.NO_FEE;
        for (Loan loan : loans) {
            total = total.add(chargesOf(loan));
        }
        return exactScale(total);
    }
}
