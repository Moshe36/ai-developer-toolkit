package com.example.library.lending;

import java.time.Instant;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Selected when {@code library.lending.overdue-block.enabled} is false: overdue copies never block a member. */
@Component
@ConditionalOnProperty(prefix = "library.lending.overdue-block", name = "enabled", havingValue = "false")
public class DisabledOverdueBlockRule implements MemberOverdueBlockRule {

    @Override
    public boolean enabled() {
        return false;
    }

    @Override
    public boolean isBlocked(Long memberId, Instant now) {
        return false;
    }

    @Override
    public void verifyNotBlocked(Long memberId, Instant now) {
        // the overdue block is switched off by configuration
    }
}
