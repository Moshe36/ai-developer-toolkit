package com.example.library.payment;

import java.time.Clock;

import com.example.library.balance.MemberBalanceService;
import com.example.library.balance.MemberBalanceUtils;
import com.example.library.domain.Member;
import com.example.library.domain.Payment;
import com.example.library.exception.InvalidFieldException;
import com.example.library.lending.Processor;
import com.example.library.service.MemberService;

import java.math.BigDecimal;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records one payment: locks the member so that concurrent payments see each other's effect, checks the amount rules and
 * the balance, stores the payment at the clock's time and publishes {@link PaymentRecordedEvent}.
 */
@Component
public class RecordPaymentProcessor implements Processor<RecordPaymentCommand, Payment> {

    private final MemberService memberService;
    private final MemberBalanceService balances;
    private final PaymentRepository payments;
    private final PaymentMapper mapper;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public RecordPaymentProcessor(MemberService memberService, MemberBalanceService balances, PaymentRepository payments,
            PaymentMapper mapper, Clock clock, ApplicationEventPublisher events) {
        this.memberService = memberService;
        this.balances = balances;
        this.payments = payments;
        this.mapper = mapper;
        this.clock = clock;
        this.events = events;
    }

    @Override
    @Transactional
    public Payment process(RecordPaymentCommand command) {
        Member member = memberService.getForUpdate(command.memberId());
        PaymentAmountRule.firstViolation(command.amount()).ifPresent(rule -> {
            throw new InvalidFieldException(PaymentConstants.FIELD_AMOUNT, rule.message());
        });
        BigDecimal balance = balances.balanceOf(member.getId());
        if (MemberBalanceUtils.exceeds(command.amount(), balance)) {
            throw new PaymentExceedsBalanceException(member.getId(), command.amount(), balance);
        }
        Payment saved = payments.saveAndFlush(mapper.toEntity(command, clock.instant()));
        events.publishEvent(new PaymentRecordedEvent(saved.getId(), saved.getMemberId(), saved.getAmount()));
        return saved;
    }
}
