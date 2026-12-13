package com.example.library.event;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import com.example.library.condition.ConditionStrategyFactory;
import com.example.library.condition.ConditionStrategyRegistry;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyCondition;
import com.example.library.domain.Loan;
import com.example.library.lending.LendingAction;
import com.example.library.repository.CopyRepository;
import com.example.library.repository.LoanRepository;

import org.junit.jupiter.api.Test;

class ConditionIntegrityListenerV2Test {

    private final LoanRepository loans = mock(LoanRepository.class);
    private final CopyRepository copies = mock(CopyRepository.class);
    private final ConditionIntegrityListenerV2 listener = new ConditionIntegrityListenerV2(loans, copies,
            new ConditionStrategyRegistry(new ConditionStrategyFactory()));

    private void stub(CopyCondition loanCondition, CopyCondition copyCondition) {
        Loan loan = new Loan();
        loan.setId(5L);
        loan.setCondition(loanCondition);
        Copy copy = new Copy();
        copy.setId(7L);
        copy.setCondition(copyCondition);
        when(loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(7L)).thenReturn(List.of(loan));
        when(copies.findById(7L)).thenReturn(Optional.of(copy));
    }

    @Test
    void matchingConditionsPass() {
        stub(CopyCondition.WORN, CopyCondition.WORN);

        assertThatCode(() -> listener.onLendingEvent(LendingEvent.returned(7L, 9L, CopyCondition.WORN)))
                .doesNotThrowAnyException();
    }

    @Test
    void eventWithoutConditionExpectsGood() {
        stub(CopyCondition.GOOD, CopyCondition.GOOD);

        assertThatCode(() -> listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 7L, 9L)))
                .doesNotThrowAnyException();
    }

    @Test
    void loanMismatchAbortsTheTransaction() {
        stub(CopyCondition.GOOD, CopyCondition.WORN);

        assertThatThrownBy(() -> listener.onLendingEvent(LendingEvent.returned(7L, 9L, CopyCondition.WORN)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Loan 5");
    }

    @Test
    void copyMismatchAbortsTheTransaction() {
        stub(CopyCondition.WORN, CopyCondition.GOOD);

        assertThatThrownBy(() -> listener.onLendingEvent(LendingEvent.returned(7L, 9L, CopyCondition.WORN)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Copy 7");
    }

    @Test
    void otherActionsAreIgnored() {
        listener.onLendingEvent(new LendingEvent(LendingAction.LOST, 7L, 9L));

        verifyNoInteractions(loans, copies);
    }
}