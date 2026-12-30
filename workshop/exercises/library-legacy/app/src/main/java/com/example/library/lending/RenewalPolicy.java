package com.example.library.lending;

import java.time.Instant;

import com.example.library.domain.Copy;

public interface RenewalPolicy {

    /** Refuses the renewal of a checked-out copy that has used up its renewals or is overdue at {@code now}. */
    void verifyRenewable(Copy copy, Instant now);

    /** The due date after one more renewal of the copy. */
    Instant extendedDueAt(Copy copy);
}