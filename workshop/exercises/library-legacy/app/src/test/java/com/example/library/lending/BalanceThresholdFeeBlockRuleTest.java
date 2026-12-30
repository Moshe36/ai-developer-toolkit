package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import com.example.library.balance.MemberBalanceService;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;

import org.junit.jupiter.api.Test;

class BalanceThresholdFeeBlockRuleTest {

    private final MemberBalanceService balances = mock(MemberBalanceService.class);
    private final BalanceThresholdFeeBlockRule rule = new BalanceThresholdFeeBlockRule(balances,
            LendingRulesProperties.defaults());

    @Test
    void balanceBelowTheLimitDoesNotBlock() {
        when(balances.balanceOf(2L)).thenReturn(new BigDecimal("4.99"));

        assertThat(rule.isBlocked(2L)).isFalse();
        assertThatCode(() -> rule.verifyNotBlocked(2L)).doesNotThrowAnyException();
    }

    @Test
    void balanceAtTheLimitBlocksOnMemberId() {
        when(balances.balanceOf(2L)).thenReturn(new BigDecimal("5.00"));

        assertThat(rule.isBlocked(2L)).isTrue();
        assertThatThrownBy(() -> rule.verifyNotBlocked(2L)).isInstanceOfSatisfying(StateConflictException.class, e -> {
            assertThat(e.getCode()).isEqualTo(ErrorCode.MEMBER_FEE_LIMIT_REACHED);
            assertThat(e.getField()).isEqualTo("memberId");
        });
    }

    @Test
    void balanceAboveTheLimitBlocks() {
        when(balances.balanceOf(2L)).thenReturn(new BigDecimal("10.00"));

        assertThat(rule.isBlocked(2L)).isTrue();
    }

    @Test
    void theLimitComesFromTheProperties() {
        LendingRulesProperties properties = LendingRulesProperties.defaults();
        properties.getFeeLimit().setLimit(new BigDecimal("1"));
        when(balances.balanceOf(2L)).thenReturn(new BigDecimal("1.00"));

        assertThat(new BalanceThresholdFeeBlockRule(balances, properties).isBlocked(2L)).isTrue();
        assertThat(rule.isBlocked(2L)).isFalse();
    }

    @Test
    void disabledRuleNeverBlocks() {
        DisabledFeeBlockRule disabled = new DisabledFeeBlockRule();

        assertThat(disabled.enabled()).isFalse();
        assertThat(rule.enabled()).isTrue();
        assertThat(disabled.isBlocked(2L)).isFalse();
        assertThatCode(() -> disabled.verifyNotBlocked(2L)).doesNotThrowAnyException();
    }
}
