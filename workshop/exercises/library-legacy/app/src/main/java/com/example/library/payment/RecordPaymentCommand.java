package com.example.library.payment;

import java.math.BigDecimal;

public record RecordPaymentCommand(Long memberId, BigDecimal amount) {
}
