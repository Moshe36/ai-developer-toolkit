package com.example.library.payment;

import java.math.BigDecimal;

import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;

public class PaymentExceedsBalanceException extends StateConflictException {

    public PaymentExceedsBalanceException(Long memberId, BigDecimal amount, BigDecimal balance) {
        super(ErrorCode.PAYMENT_EXCEEDS_BALANCE,
                PaymentConstants.EXCEEDS_BALANCE_MESSAGE.formatted(amount.toPlainString(), balance.toPlainString(), memberId),
                PaymentConstants.FIELD_AMOUNT);
    }
}
