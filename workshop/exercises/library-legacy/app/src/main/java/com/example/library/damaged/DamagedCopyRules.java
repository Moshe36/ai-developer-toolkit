package com.example.library.damaged;

import com.example.library.domain.Copy;

/** A copy is listed while its current condition is DAMAGED and it has not been retired. */
public final class DamagedCopyRules {

    private DamagedCopyRules() {
    }

    public static boolean isListed(Copy copy) {
        return copy.getCondition() == DamagedCopiesConstants.LISTED_CONDITION
                && copy.getStatus() != DamagedCopiesConstants.EXCLUDED_STATUS;
    }
}