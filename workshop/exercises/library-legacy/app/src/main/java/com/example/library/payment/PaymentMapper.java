package com.example.library.payment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

import com.example.library.domain.Payment;

import org.springframework.stereotype.Component;

@Component
public class PaymentMapper {

    public RecordPaymentCommand toCommand(Long memberId, PaymentRequest request) {
        return new RecordPaymentCommand(memberId, request.amount());
    }

    /** The amount is stored with two decimals; callers have checked that it has no more. */
    public Payment toEntity(RecordPaymentCommand command, Instant paidAt) {
        Payment payment = new Payment();
        payment.setMemberId(command.memberId());
        payment.setAmount(command.amount().setScale(PaymentConstants.AMOUNT_SCALE, RoundingMode.UNNECESSARY));
        payment.setPaidAt(paidAt);
        return payment;
    }

    public PaymentResponse toResponse(Payment payment) {
        BigDecimal amount = payment.getAmount();
        return new PaymentResponse(payment.getId(), payment.getMemberId(), amount, payment.getPaidAt());
    }
}
