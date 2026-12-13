package com.example.library.payment;

import java.math.BigDecimal;

import com.example.library.validation.ValidPaymentAmount;

import jakarta.validation.constraints.NotNull;

public record PaymentRequest(@NotNull(message = "must not be null") @ValidPaymentAmount BigDecimal amount) {
}
