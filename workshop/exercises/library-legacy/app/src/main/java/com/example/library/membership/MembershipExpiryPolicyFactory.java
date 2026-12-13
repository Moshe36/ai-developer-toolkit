package com.example.library.membership;

import java.time.Clock;

/** Builds the standard policy (default validity from {@link MembershipProperties}) for code that has no bean. */
public final class MembershipExpiryPolicyFactory {

    private MembershipExpiryPolicyFactory() {
    }

    public static MembershipExpiryPolicy forClock(Clock clock) {
        return new ClockMembershipExpiryPolicy(clock, new MembershipProperties());
    }
}
