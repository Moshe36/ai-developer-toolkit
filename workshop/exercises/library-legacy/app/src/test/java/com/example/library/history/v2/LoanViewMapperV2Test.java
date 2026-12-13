package com.example.library.history.v2;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.library.domain.Loan;
import com.example.library.mapper.LoanMapper;

import org.junit.jupiter.api.Test;

class LoanViewMapperV2Test {

    private final LoanViewMapper legacy = new LoanMapper();
    private final LoanViewMapper v2 = new LoanViewMapperV2();

    @Test
    void openLoanHasNoFee() {
        Loan loan = loan();
        assertThat(v2.toResponse(loan)).isEqualTo(legacy.toResponse(loan));
        assertThat(v2.toResponse(loan).lateFee()).isNull();
    }

    @Test
    void returnedLoanWithoutStoredFeeShowsZero() {
        Loan loan = loan();
        loan.setReturnedAt(Instant.parse("2026-12-02T10:00:00Z"));
        assertThat(v2.toResponse(loan)).isEqualTo(legacy.toResponse(loan));
        assertThat(v2.toResponse(loan).lateFee()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void lostLoanKeepsFlagAndReplacementFee() {
        Loan loan = loan();
        loan.setReturnedAt(Instant.parse("2026-12-02T10:00:00Z"));
        loan.setLateFee(new BigDecimal("0.00"));
        loan.setLost(true);
        loan.setReplacementFee(new BigDecimal("15.00"));
        assertThat(v2.toResponse(loan)).isEqualTo(legacy.toResponse(loan));
        assertThat(v2.toResponse(loan).lost()).isTrue();
    }

    private Loan loan() {
        Loan loan = new Loan();
        loan.setCopyId(1L);
        loan.setMemberId(2L);
        loan.setCheckedOutAt(Instant.parse("2026-12-01T10:00:00Z"));
        loan.setDueAt(Instant.parse("2026-12-15T10:00:00Z"));
        return loan;
    }
}
