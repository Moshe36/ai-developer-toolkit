package com.example.library.lending;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;

/** What a checkout does with a copy that is held for a waiting member. */
public interface HeldCopyPolicy {

    boolean isHeld(Copy copy);

    /**
     * Allows the checkout only for the member the copy is held for and returns the status the copy gets.
     * Anyone else is refused with {@code COPY_HELD}.
     */
    CopyStatus checkout(Copy copy, Long memberId);
}
