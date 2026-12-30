package com.example.library.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import com.example.library.event.LendingEvent;
import com.example.library.lending.ConfiguredReplacementFeePolicy;
import com.example.library.lending.LendingAction;

import org.junit.jupiter.api.Test;

class LostLoanStrategyTest {

    private final Instant now = Instant.parse("2026-12-03T08:51:55.500Z");
    private final LoanHistoryService history = mock(LoanHistoryService.class);
    private final LostLoanStrategy strategy = new LostLoanStrategy(history, new ConfiguredReplacementFeePolicy(),
            Clock.fixed(now, ZoneOffset.UTC));

    @Test
    void handlesLost() {
        assertThat(strategy.handles()).isEqualTo(LendingAction.LOST);
        assertThat(new LoanRecordingStrategyRegistry(List.of(strategy)).find(LendingAction.LOST)).contains(strategy);
    }

    @Test
    void marksTheOpenLoanLostAtWholeSecondWithTheConfiguredFee() {
        strategy.record(new LendingEvent(LendingAction.LOST, 7L, 9L));

        verify(history).markLost(7L, Instant.parse("2026-12-03T08:51:55Z"), new BigDecimal("15.00"));
    }
}
