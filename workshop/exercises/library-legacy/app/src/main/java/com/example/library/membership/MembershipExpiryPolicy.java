package com.example.library.membership;

import java.time.Instant;

import com.example.library.domain.Member;

/**
 * Decides when a membership has ended. A member whose {@code expiresAt} is not after the current time of the
 * {@code Clock} bean is expired; a member without an {@code expiresAt} never expires.
 */
public interface MembershipExpiryPolicy {

    boolean isExpired(Member member);

    /** @throws MembershipExpiredException when the member's membership has expired */
    void verifyActive(Member member);

    /** The expiry a new member gets when the request names none: one year after now, in whole seconds. */
    Instant initialExpiry();

    /** Returns the requested expiry in whole seconds; refuses one that is not after now ({@code 400}). */
    Instant requireFuture(Instant requested);
}
