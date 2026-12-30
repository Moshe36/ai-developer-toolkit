package com.example.library.lending;

import java.time.Clock;
import java.time.Instant;

import com.example.library.domain.Member;

import com.example.library.membership.MembershipExpiryPolicy;
import com.example.library.membership.MembershipExpiryPolicyFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Answers the {@code blocked} flag shown on member responses: true while the member has an overdue copy at the
 * current time of the {@code Clock} bean (asked through the active {@link MemberOverdueBlockRule}) or an outstanding
 * balance at or above the fee limit (asked through the active {@link MemberFeeBlockRule}) or an expired membership
 * (asked through the {@link MembershipExpiryPolicy}).
 */
@Component
public class MemberBlockedResolver {

    private final MemberOverdueBlockRule rule;
    private final MemberFeeBlockRule feeRule;
    private final Clock clock;
    private final MembershipExpiryPolicy expiryPolicy;

    public MemberBlockedResolver(MemberOverdueBlockRule rule, Clock clock) {
        this(rule, new DisabledFeeBlockRule(), clock);
    }

    public MemberBlockedResolver(MemberOverdueBlockRule rule, MemberFeeBlockRule feeRule, Clock clock) {
        this(rule, feeRule, clock, MembershipExpiryPolicyFactory.forClock(clock));
    }

    @Autowired
    public MemberBlockedResolver(MemberOverdueBlockRule rule, MemberFeeBlockRule feeRule, Clock clock,
            MembershipExpiryPolicy expiryPolicy) {
        this.expiryPolicy = expiryPolicy;
        this.rule = rule;
        this.feeRule = feeRule;
        this.clock = clock;
    }

    public boolean isBlocked(Member member) {
        return rule.isBlocked(member.getId(), Instant.now(clock)) || feeRule.isBlocked(member.getId())
                || expiryPolicy.isExpired(member);
    }
}