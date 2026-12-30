package com.example.library.service.memberupdate;

import com.example.library.membership.MembershipExpiryPolicy;

/** A replacement that names an expiry must name a future one; no expiry keeps the member's current one. */
public class MembershipExpiryStep implements MemberUpdateStep {

    private final MembershipExpiryPolicy policy;

    public MembershipExpiryStep(MembershipExpiryPolicy policy) {
        this.policy = policy;
    }

    @Override
    public MemberUpdateCommand apply(MemberUpdateCommand command) {
        if (command.changes().getExpiresAt() != null) {
            command.changes().setExpiresAt(policy.requireFuture(command.changes().getExpiresAt()));
        }
        return command;
    }
}
