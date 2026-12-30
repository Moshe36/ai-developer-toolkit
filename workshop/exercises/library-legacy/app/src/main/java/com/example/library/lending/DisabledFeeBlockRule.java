package com.example.library.lending;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Selected when {@code library.lending.fee-limit.enabled} is false: the balance never blocks a member. */
@Component
@ConditionalOnProperty(prefix = "library.lending.fee-limit", name = "enabled", havingValue = "false")
public class DisabledFeeBlockRule implements MemberFeeBlockRule {

    @Override
    public boolean enabled() {
        return false;
    }

    @Override
    public boolean isBlocked(Long memberId) {
        return false;
    }

    @Override
    public void verifyNotBlocked(Long memberId) {
        // the fee block is switched off by configuration
    }
}
