package com.example.library.payment;

import java.math.BigDecimal;

import com.example.library.balance.MemberBalanceService;
import com.example.library.balance.MemberBalanceUtils;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Runs first after a payment is recorded: the balance must not have gone below zero, otherwise the transaction aborts. */
@Component
public class PaymentBalanceIntegrityListener {

    private final MemberBalanceService balances;

    public PaymentBalanceIntegrityListener(MemberBalanceService balances) {
        this.balances = balances;
    }

    @EventListener
    @Order(1)
    public void onPaymentRecorded(PaymentRecordedEvent event) {
        BigDecimal balance = balances.balanceOf(event.memberId());
        if (MemberBalanceUtils.isNegative(balance)) {
            throw new IllegalStateException(PaymentConstants.NEGATIVE_BALANCE_MESSAGE.formatted(event.paymentId(),
                    event.memberId(), balance.toPlainString()));
        }
    }
}
