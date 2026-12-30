package com.example.library.payment;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(Long id, Long memberId, BigDecimal amount, Instant paidAt) {
}
