package com.example.library.dto;

import com.example.library.validation.ValidLoanDays;

import jakarta.validation.constraints.NotNull;

public record CheckoutRequest(@NotNull(message = "must not be null") Long memberId, @ValidLoanDays Long loanDays) {
}
