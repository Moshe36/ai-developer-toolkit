package com.example.library.event;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.library.balance.MemberBalanceService;
import com.example.library.lending.BalanceThresholdFeeBlockRule;
import com.example.library.lending.DisabledFeeBlockRule;
import com.example.library.lending.LendingAction;
import com.example.library.lending.LendingRulesProperties;

import org.junit.jupiter.api.Test;

class MemberFeeIntegrityListenerTest {

    private final MemberBalanceService balances = mock(MemberBalanceService.class);
    private final LendingRulesProperties properties = LendingRulesProperties.defaults();
    private final MemberFeeIntegrityListener listener = new MemberFeeIntegrityListener(balances,
            new BalanceThresholdFeeBlockRule(balances, properties), properties);
    private final Instant out = Instant.parse("2026-12-03T08:51:55Z");
    private final Instant due = Instant.parse("2026-12-17T08:51:55Z");

    private LendingEvent checkout() {
        return new LendingEvent(LendingAction.CHECKOUT, 1L, 2L, due, out);
    }

    @Test
    void checkoutBelowTheLimitIsAccepted() {
        when(balances.balanceOf(2L)).thenReturn(new BigDecimal("4.99"));

        assertThatCode(() -> listener.onLendingEvent(checkout())).doesNotThrowAnyException();
    }

    @Test
    void checkoutAtTheLimitIsRefused() {
        when(balances.balanceOf(2L)).thenReturn(new BigDecimal("5.00"));

        assertThatThrownBy(() -> listener.onLendingEvent(checkout())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void otherActionsAreNotChecked() {
        listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 1L, 2L));
        listener.onLendingEvent(new LendingEvent(LendingAction.RENEW, 1L, 2L, due));

        verifyNoInteractions(balances);
    }

    @Test
    void doesNothingWhileTheBlockIsDisabled() {
        new MemberFeeIntegrityListener(balances, new DisabledFeeBlockRule(), properties).onLendingEvent(checkout());

        verifyNoInteractions(balances);
    }
}
