package com.example.library.payment;

import java.math.BigDecimal;
import java.util.List;

import com.example.library.domain.Payment;

public interface PaymentService {

    /** Records a payment towards the member's late fees; there is deliberately no way to change or remove one. */
    Payment record(Long memberId, BigDecimal amount);

    /** The member's payments, newest first. */
    List<Payment> listForMember(Long memberId);
}
