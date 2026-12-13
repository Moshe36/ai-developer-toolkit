package com.example.library.event;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import com.example.library.balance.MemberBalanceService;
import com.example.library.domain.Loan;
import com.example.library.lending.LendingAction;
import com.example.library.repository.LoanRepository;

import org.junit.jupiter.api.Test;

class MemberBalanceIntegrityListenerTest {

    private final LoanRepository loans = mock(LoanRepository.class);
    private final MemberBalanceService balances = mock(MemberBalanceService.class);
    private final MemberBalanceIntegrityListener listener = new MemberBalanceIntegrityListener(loans, balances);

    private void closedLoan(BigDecimal fee) {
        Loan loan = new Loan();
        loan.setId(1L);
        loan.setLateFee(fee);
        when(loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(5L)).thenReturn(List.of(loan));
    }

    @Test
    void acceptsBalanceThatCoversTheClosedLoanFee() {
        closedLoan(new BigDecimal("1.00"));
        when(balances.balanceOf(2L)).thenReturn(new BigDecimal("1.50"));

        assertThatCode(() -> listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 5L, 2L)))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsBalanceBelowTheClosedLoanFee() {
        closedLoan(new BigDecimal("1.00"));
        when(balances.balanceOf(2L)).thenReturn(new BigDecimal("0.75"));

        assertThatThrownBy(() -> listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 5L, 2L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsLoanWithoutFee() {
        closedLoan(null);
        when(balances.balanceOf(2L)).thenReturn(new BigDecimal("0.00"));

        assertThatThrownBy(() -> listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 5L, 2L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void ignoresOtherActions() {
        assertThatCode(() -> listener.onLendingEvent(new LendingEvent(LendingAction.CHECKOUT, 5L, 2L)))
                .doesNotThrowAnyException();
        verifyNoInteractions(loans, balances);
    }
}
