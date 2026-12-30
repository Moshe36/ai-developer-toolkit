package com.example.library.service.memberupdate;

import java.util.List;

import com.example.library.membership.MembershipExpiryPolicy;
import com.example.library.repository.MemberRepository;

public final class MemberUpdateChainFactory {

    private MemberUpdateChainFactory() {
    }

    /** Steps run in order: email key, email ownership, then type. */
    public static MemberUpdateChain create(MemberRepository repository) {
        return new MemberUpdateChain(List.of(new EmailKeyStep(), new EmailOwnershipStep(repository), new MemberTypeStep()));
    }

    /** Like {@link #create(MemberRepository)}, with the expiry check last. */
    public static MemberUpdateChain create(MemberRepository repository, MembershipExpiryPolicy expiryPolicy) {
        return new MemberUpdateChain(List.of(new EmailKeyStep(), new EmailOwnershipStep(repository),
                new MemberTypeStep(), new MembershipExpiryStep(expiryPolicy)));
    }
}
