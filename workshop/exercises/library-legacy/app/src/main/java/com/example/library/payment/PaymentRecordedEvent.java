package com.example.library.payment;

import java.math.BigDecimal;

public record PaymentRecordedEvent(Long paymentId, Long memberId, BigDecimal amount) {
}
