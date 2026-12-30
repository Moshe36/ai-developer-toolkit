package com.example.library.payment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import com.example.library.balance.MemberBalanceService;

import org.junit.jupiter.api.Test;

class PaymentListenersTest {

    private final MemberBalanceService balances = mock(MemberBalanceService.class);
    private final PaymentBalanceIntegrityListener integrity = new PaymentBalanceIntegrityListener(balances);
    private final PaymentRecordedEvent event = new PaymentRecordedEvent(1L, 5L, new BigDecimal("0.75"));

    @Test
    void zeroOrPositiveBalanceAfterAPaymentIsFine() {
        when(balances.balanceOf(5L)).thenReturn(new BigDecimal("0.00"));

        assertThatCode(() -> integrity.onPaymentRecorded(event)).doesNotThrowAnyException();
    }

    @Test
    void negativeBalanceAfterAPaymentAbortsTheTransaction() {
        when(balances.balanceOf(5L)).thenReturn(new BigDecimal("-0.01"));

        assertThatThrownBy(() -> integrity.onPaymentRecorded(event)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void auditListenerOnlyLogs() {
        assertThatCode(() -> new PaymentAuditListener().onPaymentRecorded(event)).doesNotThrowAnyException();
    }
}
