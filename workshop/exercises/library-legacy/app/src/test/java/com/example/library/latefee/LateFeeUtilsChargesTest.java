package com.example.library.latefee;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.example.library.domain.Loan;

import org.junit.jupiter.api.Test;

class LateFeeUtilsChargesTest {

    private Loan loan(String lateFee, String replacementFee) {
        Loan loan = new Loan();
        loan.setLateFee(lateFee == null ? null : new BigDecimal(lateFee));
        loan.setReplacementFee(replacementFee == null ? null : new BigDecimal(replacementFee));
        return loan;
    }

    @Test
    void chargesAddLateAndReplacementFees() {
        assertThat(LateFeeUtils.chargesOf(loan("0.75", "15.00"))).isEqualTo(new BigDecimal("15.75"));
        assertThat(LateFeeUtils.chargesOf(loan("0.00", "15.00"))).isEqualTo(new BigDecimal("15.00"));
        assertThat(LateFeeUtils.chargesOf(loan(null, null))).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void sumCountsReplacementFeesToo() {
        assertThat(LateFeeUtils.sumFees(List.of(loan("0.50", null), loan("0.00", "15.00"), loan(null, null))))
                .isEqualTo(new BigDecimal("15.50"));
    }

    @Test
    void settleLostClosesWithoutLateFeeAndFlagsTheLoan() {
        Loan open = loan(null, null);
        open.setDueAt(Instant.parse("2026-11-01T00:00:00Z"));
        Instant at = Instant.parse("2026-12-03T08:51:55Z");

        Loan closed = LateFeeHelper.settleLost(open, at, new BigDecimal("15"));

        assertThat(closed.isLost()).isTrue();
        assertThat(closed.getReturnedAt()).isEqualTo(at);
        assertThat(closed.getLateFee()).isEqualTo(new BigDecimal("0.00"));
        assertThat(closed.getReplacementFee()).isEqualTo(new BigDecimal("15.00"));
    }
}
