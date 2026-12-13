package com.example.library.history;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import com.example.library.domain.Loan;
import com.example.library.event.LendingEvent;
import com.example.library.lending.LendingAction;
import com.example.library.repository.LoanRepository;

import org.junit.jupiter.api.Test;

class LoanHistoryIntegrityListenerTest {

    private final Instant out = Instant.parse("2026-12-01T10:00:00Z");
    private final Instant due = Instant.parse("2026-12-15T10:00:00Z");

    private final LoanRepository loans = mock(LoanRepository.class);
    private final LoanHistoryIntegrityListener listener = new LoanHistoryIntegrityListener(loans);

    private Loan openLoan(long memberId, Instant dueAt) {
        Loan loan = new Loan();
        loan.setCopyId(7L);
        loan.setMemberId(memberId);
        loan.setCheckedOutAt(out);
        loan.setDueAt(dueAt);
        return loan;
    }

    private LendingEvent checkout() {
        return new LendingEvent(LendingAction.CHECKOUT, 7L, 9L, due, out);
    }

    @Test
    void checkoutMatchingOpenLoanPasses() {
        when(loans.findByCopyIdAndReturnedAtIsNull(7L)).thenReturn(Optional.of(openLoan(9L, due)));

        assertThatCode(() -> listener.onLendingEvent(checkout())).doesNotThrowAnyException();
    }

    @Test
    void checkoutWithoutOpenLoanIsRefused() {
        when(loans.findByCopyIdAndReturnedAtIsNull(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> listener.onLendingEvent(checkout())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void checkoutWithOtherMemberOrDueDateIsRefused() {
        when(loans.findByCopyIdAndReturnedAtIsNull(7L)).thenReturn(Optional.of(openLoan(10L, due)));
        assertThatThrownBy(() -> listener.onLendingEvent(checkout())).isInstanceOf(IllegalStateException.class);

        when(loans.findByCopyIdAndReturnedAtIsNull(7L)).thenReturn(Optional.of(openLoan(9L, due.plusSeconds(1))));
        assertThatThrownBy(() -> listener.onLendingEvent(checkout())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void renewalNeedsOpenLoanWithNewDueDate() {
        LendingEvent renewal = new LendingEvent(LendingAction.RENEW, 7L, 9L, due);
        when(loans.findByCopyIdAndReturnedAtIsNull(7L)).thenReturn(Optional.of(openLoan(9L, due)));
        assertThatCode(() -> listener.onLendingEvent(renewal)).doesNotThrowAnyException();

        when(loans.findByCopyIdAndReturnedAtIsNull(7L)).thenReturn(Optional.of(openLoan(9L, out)));
        assertThatThrownBy(() -> listener.onLendingEvent(renewal)).isInstanceOf(IllegalStateException.class);

        when(loans.findByCopyIdAndReturnedAtIsNull(7L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> listener.onLendingEvent(renewal)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void returnNeedsNoOpenLoan() {
        when(loans.findByCopyIdAndReturnedAtIsNull(7L)).thenReturn(Optional.empty());
        assertThatCode(() -> listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 7L, 9L)))
                .doesNotThrowAnyException();

        when(loans.findByCopyIdAndReturnedAtIsNull(7L)).thenReturn(Optional.of(openLoan(9L, due)));
        assertThatThrownBy(() -> listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 7L, 9L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void lostNeedsNoOpenLoan() {
        when(loans.findByCopyIdAndReturnedAtIsNull(7L)).thenReturn(Optional.empty());
        assertThatCode(() -> listener.onLendingEvent(new LendingEvent(LendingAction.LOST, 7L, 9L)))
                .doesNotThrowAnyException();

        when(loans.findByCopyIdAndReturnedAtIsNull(7L)).thenReturn(Optional.of(openLoan(9L, due)));
        assertThatThrownBy(() -> listener.onLendingEvent(new LendingEvent(LendingAction.LOST, 7L, 9L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void retireIsIgnored() {
        listener.onLendingEvent(new LendingEvent(LendingAction.RETIRE, 7L, null));

        verifyNoInteractions(loans);
    }
}
