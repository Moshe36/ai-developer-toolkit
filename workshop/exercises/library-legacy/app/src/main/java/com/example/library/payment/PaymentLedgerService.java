package com.example.library.payment;

import java.math.BigDecimal;
import java.util.List;

import com.example.library.domain.Payment;

/** Read side of the payments recorded for members. */
public interface PaymentLedgerService {

    /** Total of the member's payments with two decimals; {@code 0.00} when there is none. */
    BigDecimal totalPaidBy(Long memberId);

    /** The member's payments, newest first. */
    List<Payment> paymentsOf(Long memberId);
}
