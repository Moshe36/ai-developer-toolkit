package com.example.library.lending;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.domain.Member;
import com.example.library.event.HoldFulfilledEvent;
import com.example.library.event.LendingEvent;
import com.example.library.membership.MembershipExpiryPolicy;
import com.example.library.membership.MembershipExpiryPolicyFactory;
import com.example.library.service.CopyService;
import com.example.library.service.MemberService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class CheckoutProcessor implements Processor<CheckoutCommand, Copy> {

    private final CopyService copyService;
    private final MemberService memberService;
    private final CopyTransitionRules rules;
    private final Clock clock;
    private final ApplicationEventPublisher events;
    private final LoanPeriodPolicy loanPeriod;
    private final DueDateCalculator dueDates;
    private final LoanLimitRule loanLimit;
    private final LoanLimitChecker loanLimitChecker;
    private final MemberOverdueBlockRule overdueBlock;
    private final HeldCopyPolicy heldCopies;
    private final MemberFeeBlockRule feeBlock;
    private final MembershipExpiryPolicy membership;

    public CheckoutProcessor(CopyService copyService, MemberService memberService, CopyTransitionRules rules,
            Clock clock, ApplicationEventPublisher events) {
        this(copyService, memberService, rules, clock, events, new LoanPeriodPolicy(LendingRulesProperties.defaults()),
                new DaysDueDateCalculator());
    }

    public CheckoutProcessor(CopyService copyService, MemberService memberService, CopyTransitionRules rules,
            Clock clock, ApplicationEventPublisher events, LoanPeriodPolicy loanPeriod,
            DueDateCalculator dueDates) {
        this(copyService, memberService, rules, clock, events, loanPeriod, dueDates,
                new LoanLimitPolicy(LendingRulesProperties.defaults()));
    }

    public CheckoutProcessor(CopyService copyService, MemberService memberService, CopyTransitionRules rules,
            Clock clock, ApplicationEventPublisher events, LoanPeriodPolicy loanPeriod,
            DueDateCalculator dueDates, LoanLimitRule loanLimit) {
        this(copyService, memberService, rules, clock, events, loanPeriod, dueDates, loanLimit,
                new OverdueCountingBlockRule(copyService));
    }

    public CheckoutProcessor(CopyService copyService, MemberService memberService, CopyTransitionRules rules,
            Clock clock, ApplicationEventPublisher events, LoanPeriodPolicy loanPeriod,
            DueDateCalculator dueDates, LoanLimitRule loanLimit, MemberOverdueBlockRule overdueBlock) {
        this(copyService, memberService, rules, clock, events, loanPeriod, dueDates, loanLimit, overdueBlock,
                new HolderOnlyHeldCopyPolicy(rules));
    }

    public CheckoutProcessor(CopyService copyService, MemberService memberService, CopyTransitionRules rules,
            Clock clock, ApplicationEventPublisher events, LoanPeriodPolicy loanPeriod,
            DueDateCalculator dueDates, LoanLimitRule loanLimit, MemberOverdueBlockRule overdueBlock,
            HeldCopyPolicy heldCopies) {
        this(copyService, memberService, rules, clock, events, loanPeriod, dueDates, loanLimit, overdueBlock,
                heldCopies, new DisabledFeeBlockRule());
    }

    public CheckoutProcessor(CopyService copyService, MemberService memberService, CopyTransitionRules rules,
            Clock clock, ApplicationEventPublisher events, LoanPeriodPolicy loanPeriod,
            DueDateCalculator dueDates, LoanLimitRule loanLimit, MemberOverdueBlockRule overdueBlock,
            HeldCopyPolicy heldCopies, MemberFeeBlockRule feeBlock) {
        this(copyService, memberService, rules, clock, events, loanPeriod, dueDates, loanLimit, overdueBlock,
                heldCopies, feeBlock, MembershipExpiryPolicyFactory.forClock(clock));
    }

    @Autowired
    public CheckoutProcessor(CopyService copyService, MemberService memberService, CopyTransitionRules rules,
            Clock clock, ApplicationEventPublisher events, LoanPeriodPolicy loanPeriod,
            DueDateCalculator dueDates, LoanLimitRule loanLimit, MemberOverdueBlockRule overdueBlock,
            HeldCopyPolicy heldCopies, MemberFeeBlockRule feeBlock, MembershipExpiryPolicy membership) {
        this.membership = membership;
        this.feeBlock = feeBlock;
        this.heldCopies = heldCopies;
        this.loanLimit = loanLimit;
        this.overdueBlock = overdueBlock;
        this.loanLimitChecker = LoanLimitCheckerFactory.counting(copyService, loanLimit);
        this.loanPeriod = loanPeriod;
        this.dueDates = dueDates;
        this.copyService = copyService;
        this.memberService = memberService;
        this.rules = rules;
        this.clock = clock;
        this.events = events;
    }

    @Override
    @Transactional
    public Copy process(CheckoutCommand command) {
        long loanDays = loanPeriod.resolveDays(command.loanDays());
        Copy copy = copyService.getForUpdate(command.copyId());
        Member member = memberService.getForUpdate(command.memberId());
        boolean wasHeld = heldCopies.isHeld(copy);
        CopyStatus resulting = wasHeld ? heldCopies.checkout(copy, member.getId())
                : rules.apply(LendingAction.CHECKOUT, copy);
        Instant now = Instant.now(clock);
        membership.verifyActive(member);
        loanLimitChecker.verifyCanBorrowAnother(member.getId(), member.getType());
        overdueBlock.verifyNotBlocked(member.getId(), now);
        feeBlock.verifyNotBlocked(member.getId());
        copy.setStatus(resulting);
        copy.setHeldForMemberId(null);
        copy.setHoldExpiresAt(null);
        copy.setMember(member);
        Instant checkedOutAt = now.truncatedTo(ChronoUnit.SECONDS);
        copy.setCheckedOutAt(checkedOutAt);
        copy.setDueAt(dueDates.dueAt(checkedOutAt, loanDays));
        Copy saved = copyService.save(copy);
        events.publishEvent(new LendingEvent(LendingAction.CHECKOUT, saved.getId(), member.getId(), saved.getDueAt(),
                saved.getCheckedOutAt()));
        if (wasHeld) {
            events.publishEvent(new HoldFulfilledEvent(saved.getId(), saved.getBook().getId(), member.getId()));
        }
        return saved;
    }
}

