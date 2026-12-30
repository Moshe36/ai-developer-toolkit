package com.example.library.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.library.domain.Loan;

import org.junit.jupiter.api.Test;

class LoanMapperLateFeeTest {

    private final LoanMapper mapper = new LoanMapper();

    private Loan loan(Instant returnedAt, BigDecimal fee) {
        Loan loan = new Loan();
        loan.setCopyId(1L);
        loan.setMemberId(2L);
        loan.setCheckedOutAt(Instant.parse("2026-12-01T10:00:00Z"));
        loan.setDueAt(Instant.parse("2026-12-15T10:00:00Z"));
        loan.setReturnedAt(returnedAt);
        loan.setLateFee(fee);
        return loan;
    }

    @Test
    void openLoanHasNullFee() {
        assertThat(mapper.toResponse(loan(null, null)).lateFee()).isNull();
    }

    @Test
    void returnedLoanWithoutStoredFeeShowsZero() {
        assertThat(mapper.toResponse(loan(Instant.parse("2026-12-20T10:00:00Z"), null)).lateFee())
                .isEqualByComparingTo("0.00");
    }

    @Test
    void storedFeeIsShown() {
        assertThat(mapper.toResponse(loan(Instant.parse("2026-12-20T10:00:00Z"), new BigDecimal("1.25"))).lateFee())
                .isEqualByComparingTo("1.25");
    }
}
