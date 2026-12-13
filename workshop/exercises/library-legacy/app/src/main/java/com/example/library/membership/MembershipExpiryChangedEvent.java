package com.example.library.membership;

import java.time.Instant;

public record MembershipExpiryChangedEvent(Long memberId, Instant from, Instant to) {
}
