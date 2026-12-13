package com.example.library.pickup;

import java.time.Instant;

import com.example.library.domain.Copy;

/** A hold is listed while it names a member and its end is after {@code now}, the comparison the expiry uses. */
public final class HeldCopyRules {

    private HeldCopyRules() {
    }

    public static boolean isRunning(Copy copy, Instant now) {
        return copy.getHeldForMemberId() != null && copy.getHoldExpiresAt() != null
                && copy.getHoldExpiresAt().isAfter(now);
    }
}
