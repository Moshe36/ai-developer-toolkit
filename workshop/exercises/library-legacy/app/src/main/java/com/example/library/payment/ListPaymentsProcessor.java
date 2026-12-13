package com.example.library.payment;

import java.util.List;

import com.example.library.domain.Payment;
import com.example.library.lending.Processor;
import com.example.library.service.MemberService;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Lists a member's payments, newest first; an unknown member is a 404 rather than an empty list. */
@Component
public class ListPaymentsProcessor implements Processor<Long, List<Payment>> {

    private final MemberService memberService;
    private final PaymentLedgerService ledger;

    public ListPaymentsProcessor(MemberService memberService, PaymentLedgerService ledger) {
        this.memberService = memberService;
        this.ledger = ledger;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Payment> process(Long memberId) {
        memberService.getRequired(memberId);
        return ledger.paymentsOf(memberId);
    }
}
