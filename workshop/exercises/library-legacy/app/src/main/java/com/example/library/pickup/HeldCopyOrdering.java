package com.example.library.pickup;

import java.util.Comparator;

/** Soonest hold expiry first, ties by copy id. */
public final class HeldCopyOrdering {

    public static final Comparator<HeldCopyEntry> SOONEST_EXPIRY_FIRST = Comparator
            .comparing((HeldCopyEntry e) -> e.copy().getHoldExpiresAt())
            .thenComparing(e -> e.copy().getId());

    private HeldCopyOrdering() {
    }
}
