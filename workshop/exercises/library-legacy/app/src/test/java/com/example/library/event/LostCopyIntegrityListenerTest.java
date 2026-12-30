package com.example.library.event;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.example.library.balance.MemberBalanceService;
import com.example.library.domain.Loan;
import com.example.library.lending.LendingAction;
import com.example.library.repository.LoanRepository;

import org.junit.jupiter.api.Test;

class LostCopyIntegrityListenerTest {

    private final LoanRepository loans = mock(LoanRepository.class);
    private final MemberBalanceService balances = mock(MemberBalanceService.class);
    private final LostCopyIntegrityListener listener = new LostCopyIntegrityListener(loans, balances);
    private final LendingEvent lost = new LendingEvent(LendingAction.LOST, 5L, 2L);

    private Loan loan(boolean isLost, BigDecimal replacementFee) {
        Loan loan = new Loan();
        loan.setId(11L);
        loan.setReturnedAt(Instant.parse("2026-12-03T08:51:55Z"));
        loan.setLost(isLost);
        loan.setReplacementFee(replacementFee);
        return loan;
    }

    @Test
    void acceptsLostLoanWhoseFeeIsInTheBalance() {
        when(loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(5L))
                .thenReturn(List.of(loan(true, new BigDecimal("15.00"))));
        when(balances.balanceOf(2L)).thenReturn(new BigDecimal("15.00"));

        assertThatCode(() -> listener.onLendingEvent(lost)).doesNotThrowAnyException();
    }

    @Test
    void refusesLoanNotMarkedLost() {
        when(loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(5L))
                .thenReturn(List.of(loan(false, new BigDecimal("15.00"))));

        assertThatThrownBy(() -> listener.onLendingEvent(lost)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refusesLostLoanWithoutReplacementFee() {
        when(loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(5L)).thenReturn(List.of(loan(true, null)));

        assertThatThrownBy(() -> listener.onLendingEvent(lost)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refusesBalanceThatMissesTheFee() {
        when(loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(5L))
                .thenReturn(List.of(loan(true, new BigDecimal("15.00"))));
        when(balances.balanceOf(2L)).thenReturn(new BigDecimal("14.99"));

        assertThatThrownBy(() -> listener.onLendingEvent(lost)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refusesMissingLoan() {
        when(loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(5L)).thenReturn(List.of());

        assertThatThrownBy(() -> listener.onLendingEvent(lost)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void ignoresOtherActions() {
        listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 5L, 2L));
        listener.onLendingEvent(new LendingEvent(LendingAction.RETIRE, 5L, null));

        verifyNoInteractions(loans, balances);
    }
}
