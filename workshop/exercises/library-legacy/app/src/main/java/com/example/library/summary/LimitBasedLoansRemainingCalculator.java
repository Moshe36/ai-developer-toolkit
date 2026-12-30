package com.example.library.summary;

import com.example.library.domain.MemberType;
import com.example.library.lending.LoanLimitRule;

import org.springframework.stereotype.Component;

/** The loan limit comes from the {@link LoanLimitRule} ({@code library.lending.member-limit}); never below 0. */
@Component
public class LimitBasedLoansRemainingCalculator implements LoansRemainingCalculator {

    private final LoanLimitRule rule;

    public LimitBasedLoansRemainingCalculator(LoanLimitRule rule) {
        this.rule = rule;
    }

    @Override
    public long remaining(long copiesOnLoan) {
        return Math.max(0L, rule.maxCheckedOut() - copiesOnLoan);
    }

    @Override
    public long remaining(MemberType type, long copiesOnLoan) {
        return Math.max(0L, rule.maxCheckedOut(type) - copiesOnLoan);
    }
}
