package com.example.library.membership;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import com.example.library.domain.Member;
import com.example.library.exception.InvalidFieldException;

import org.springframework.stereotype.Component;

@Component
public class ClockMembershipExpiryPolicy implements MembershipExpiryPolicy {

    private final Clock clock;
    private final MembershipProperties properties;

    public ClockMembershipExpiryPolicy(Clock clock, MembershipProperties properties) {
        this.clock = clock;
        this.properties = properties;
    }

    @Override
    public boolean isExpired(Member member) {
        Instant expiresAt = member.getExpiresAt();
        return expiresAt != null && !expiresAt.isAfter(Instant.now(clock));
    }

    @Override
    public void verifyActive(Member member) {
        if (isExpired(member)) {
            throw new MembershipExpiredException(member.getId(), member.getExpiresAt());
        }
    }

    @Override
    public Instant initialExpiry() {
        return Instant.now(clock).truncatedTo(ChronoUnit.SECONDS).atOffset(ZoneOffset.UTC)
                .plusYears(properties.getDefaultYears()).toInstant();
    }

    @Override
    public Instant requireFuture(Instant requested) {
        Instant wholeSeconds = requested.truncatedTo(ChronoUnit.SECONDS);
        if (!wholeSeconds.isAfter(Instant.now(clock))) {
            throw new InvalidFieldException(MembershipConstants.FIELD_EXPIRES_AT,
                    MembershipConstants.EXPIRES_AT_FUTURE_RULE);
        }
        return wholeSeconds;
    }
}
