package com.example.library.dto;

import java.time.Instant;

import com.example.library.constants.ConditionConstants;
import com.example.library.domain.CopyCondition;
import com.example.library.domain.CopyStatus;

public record CopyResponse(Long id, Long bookId, CopyStatus status, Long memberId, Instant checkedOutAt,
        Instant dueAt, int renewals, Long heldForMemberId, Instant holdExpiresAt, CopyCondition condition) {

    /** A copy in the default condition (GOOD). */
    public CopyResponse(Long id, Long bookId, CopyStatus status, Long memberId, Instant checkedOutAt,
            Instant dueAt, int renewals, Long heldForMemberId, Instant holdExpiresAt) {
        this(id, bookId, status, memberId, checkedOutAt, dueAt, renewals, heldForMemberId, holdExpiresAt,
                ConditionConstants.DEFAULT_CONDITION);
    }

    /** A copy that is not held: both hold fields are {@code null}. */
    public CopyResponse(Long id, Long bookId, CopyStatus status, Long memberId, Instant checkedOutAt,
            Instant dueAt, int renewals) {
        this(id, bookId, status, memberId, checkedOutAt, dueAt, renewals, null, null);
    }
}
