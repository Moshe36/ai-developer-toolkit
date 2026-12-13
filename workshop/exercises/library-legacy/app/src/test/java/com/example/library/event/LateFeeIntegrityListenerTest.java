package com.example.library.event;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.example.library.domain.Loan;
import com.example.library.latefee.LateFeeProperties;
import com.example.library.lending.LendingAction;
import com.example.library.repository.LoanRepository;

import org.junit.jupiter.api.Test;

class LateFeeIntegrityListenerTest {

    private final LoanRepository loans = mock(LoanRepository.class);
    private final LateFeeIntegrityListener listener = new LateFeeIntegrityListener(loans, new LateFeeProperties());

    private void newestLoan(Instant returnedAt, BigDecimal fee) {
        Loan loan = new Loan();
        loan.setId(1L);
        loan.setReturnedAt(returnedAt);
        loan.setLateFee(fee);
        when(loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(5L)).thenReturn(List.of(loan));
    }

    @Test
    void acceptsReturnedLoanWithFeeInRange() {
        newestLoan(Instant.now(), new BigDecimal("10.00"));
        assertThatCode(() -> listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 5L, 2L)))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsMissingFee() {
        newestLoan(Instant.now(), null);
        assertThatThrownBy(() -> listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 5L, 2L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsFeeAboveMaximum() {
        newestLoan(Instant.now(), new BigDecimal("10.25"));
        assertThatThrownBy(() -> listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 5L, 2L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void ignoresOtherActions() {
        assertThatCode(() -> listener.onLendingEvent(new LendingEvent(LendingAction.RETIRE, 5L, null)))
                .doesNotThrowAnyException();
    }
}
