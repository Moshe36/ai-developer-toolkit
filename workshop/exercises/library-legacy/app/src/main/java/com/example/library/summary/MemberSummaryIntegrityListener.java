package com.example.library.summary;

import com.example.library.lending.LoanLimitRule;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Aborts the request if the numbers are negative or the remaining loans do not match the loan limit. */
@Component
public class MemberSummaryIntegrityListener {

    private final LoanLimitRule rule;

    public MemberSummaryIntegrityListener(LoanLimitRule rule) {
        this.rule = rule;
    }

    @EventListener
    @Order(1)
    public void onSummaryComputed(MemberSummaryComputedEvent event) {
        long expected = Math.max(0L, rule.maxCheckedOut(event.memberType()) - event.copiesOnLoan());
        if (event.copiesOnLoan() < 0 || event.overdueCopies() < 0 || event.loansRemaining() != expected) {
            throw new IllegalStateException("Inconsistent summary for member " + event.memberId() + ": onLoan="
                    + event.copiesOnLoan() + " overdue=" + event.overdueCopies() + " remaining="
                    + event.loansRemaining());
        }
    }
}
