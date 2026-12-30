package com.example.library.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Instant;

import com.example.library.event.LendingEvent;
import com.example.library.lending.LendingAction;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RenewLoanStrategyMockTest {

    @Mock
    LoanHistoryService history;

    @InjectMocks
    RenewLoanStrategy strategy;

    @Test
    void handlesOnlyRenewals() {
        assertThat(strategy.handles()).isEqualTo(LendingAction.RENEW);
    }

    @Test
    void recordExtendsTheOpenLoanToTheEventDueDate() {
        Instant due = Instant.parse("2026-12-31T08:51:55Z");

        strategy.record(new LendingEvent(LendingAction.RENEW, 7L, 9L, due));

        verify(history).extend(7L, due);
    }

    @Test
    void recordWithoutDueDateFailsAndTouchesNothing() {
        assertThatThrownBy(() -> strategy.record(new LendingEvent(LendingAction.RENEW, 7L, 9L, null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("copy 7");
        verifyNoInteractions(history);
    }
}
