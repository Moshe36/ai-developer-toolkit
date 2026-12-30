package com.example.library.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import com.example.library.domain.CopyCondition;
import com.example.library.event.LendingEvent;
import com.example.library.lending.LendingAction;

import org.junit.jupiter.api.Test;

class LoanHistoryListenerTest {

    private final Instant out = Instant.parse("2026-12-01T10:00:00Z");
    private final Instant due = Instant.parse("2026-12-15T10:00:00Z");
    private final Instant now = Instant.parse("2026-12-03T08:51:55.500Z");

    private final LoanHistoryService history = mock(LoanHistoryService.class);
    private final LoanHistoryListener listener = new LoanHistoryListener(new LoanRecordingStrategyRegistry(List.of(
            new OpenLoanStrategy(history), new CompleteLoanStrategy(history, Clock.fixed(now, ZoneOffset.UTC)))));

    @Test
    void checkoutOpensLoan() {
        listener.onLendingEvent(new LendingEvent(LendingAction.CHECKOUT, 7L, 9L, due, out));

        verify(history).open(7L, 9L, out, due);
    }

    @Test
    void returnCompletesLoanAtWholeSecondOfClock() {
        listener.onLendingEvent(LendingEvent.returned(7L, 9L, CopyCondition.WORN));

        verify(history).close(7L, Instant.parse("2026-12-03T08:51:55Z"), CopyCondition.WORN);
    }

    @Test
    void renewalMovesDueDateOfOpenLoan() {
        LoanHistoryListener renewing = new LoanHistoryListener(
                new LoanRecordingStrategyRegistry(List.of(new RenewLoanStrategy(history))));

        renewing.onLendingEvent(new LendingEvent(LendingAction.RENEW, 7L, 9L, due));

        verify(history).extend(7L, due);
    }

    @Test
    void renewalWithoutDueDateIsRefused() {
        LoanHistoryListener renewing = new LoanHistoryListener(
                new LoanRecordingStrategyRegistry(List.of(new RenewLoanStrategy(history))));

        assertThatThrownBy(() -> renewing.onLendingEvent(new LendingEvent(LendingAction.RENEW, 7L, 9L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void retireLeavesHistoryAlone() {
        listener.onLendingEvent(new LendingEvent(LendingAction.RETIRE, 7L, null));

        verifyNoInteractions(history);
    }

    @Test
    void checkoutWithoutCheckoutTimeIsRefused() {
        assertThatThrownBy(() -> listener.onLendingEvent(new LendingEvent(LendingAction.CHECKOUT, 7L, 9L, due)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(history);
    }

    @Test
    void registryRejectsTwoStrategiesForOneAction() {
        LoanRecordingStrategy first = new OpenLoanStrategy(history);
        LoanRecordingStrategy second = mock(LoanRecordingStrategy.class);
        when(second.handles()).thenReturn(LendingAction.CHECKOUT);

        assertThatThrownBy(() -> new LoanRecordingStrategyRegistry(List.of(first, second)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(new LoanRecordingStrategyRegistry(List.of(first)).find(LendingAction.RETURN)).isEmpty();
    }
}
