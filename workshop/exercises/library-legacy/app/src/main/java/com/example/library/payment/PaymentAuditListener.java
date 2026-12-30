package com.example.library.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class PaymentAuditListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentAuditListener.class);

    @EventListener
    @Order(2)
    public void onPaymentRecorded(PaymentRecordedEvent event) {
        log.info("Payment audit: paymentId={} memberId={} amount={}", event.paymentId(), event.memberId(),
                event.amount().toPlainString());
    }
}
