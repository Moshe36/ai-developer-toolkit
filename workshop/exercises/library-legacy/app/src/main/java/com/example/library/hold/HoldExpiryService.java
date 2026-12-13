package com.example.library.hold;

import java.time.Instant;

/** Ends the holds that ran out: the reservation expires and the copy goes on to the next member or is freed. */
public interface HoldExpiryService {

    /** A hold is expired when {@code now} is not before its {@code holdExpiresAt}. Returns how many were ended. */
    int expireDueHolds(Instant now);
}
