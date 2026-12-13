package com.example.library.hold;

import java.time.Instant;

import com.example.library.domain.Copy;

/**
 * Holds copies for waiting members. The methods change the given copy only; the caller saves it, inside the
 * transaction in which it locked the copy.
 */
public interface HoldService {

    /** Holds the copy for the first waiting member, if any. Returns whether the copy is now {@code HELD}. */
    boolean placeHold(Copy copy, Instant now);

    /** Ends the hold on a {@code HELD} copy: it is held for the next waiting member, or becomes {@code AVAILABLE}. */
    void release(Copy copy, Instant now);

    /** Clears the hold fields without changing the status. */
    void clear(Copy copy);
}
