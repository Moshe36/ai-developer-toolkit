package com.example.library.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import com.example.library.domain.Payment;

import org.junit.jupiter.api.Test;

class PaymentLedgerServiceImplTest {

    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final PaymentLedgerServiceImpl ledger = new PaymentLedgerServiceImpl(payments);

    @Test
    void noPaymentsTotalZeroWithTwoDecimals() {
        when(payments.sumAmountByMemberId(3L)).thenReturn(null);

        assertThat(ledger.totalPaidBy(3L)).isEqualTo(new BigDecimal("0.00"));
        assertThat(ledger.totalPaidBy(3L).scale()).isEqualTo(2);
    }

    @Test
    void totalIsTheRepositorySum() {
        when(payments.sumAmountByMemberId(3L)).thenReturn(new BigDecimal("4.5").setScale(2));

        assertThat(ledger.totalPaidBy(3L)).isEqualTo(new BigDecimal("4.50"));
    }

    @Test
    void paymentsComeFromTheNewestFirstQuery() {
        Payment payment = new Payment();
        when(payments.findByMemberIdOrderByPaidAtDescIdDesc(3L)).thenReturn(List.of(payment));

        assertThat(ledger.paymentsOf(3L)).containsExactly(payment);
    }

    @Test
    void overpaymentExceptionIsAConflictOnTheAmountField() {
        PaymentExceedsBalanceException ex = new PaymentExceedsBalanceException(3L, new BigDecimal("5.00"), new BigDecimal("1.00"));

        assertThat(ex.getCode().name()).isEqualTo("PAYMENT_EXCEEDS_BALANCE");
        assertThat(ex.getCode().status().value()).isEqualTo(409);
        assertThat(ex.getField()).isEqualTo("amount");
    }
}
