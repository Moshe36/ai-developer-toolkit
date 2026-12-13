package com.example.library.event;

import java.time.Instant;

import com.example.library.domain.CopyCondition;
import com.example.library.lending.LendingAction;

/**
 * {@code checkedOutAt} is only set on checkout events, together with {@code dueAt}; {@code condition} is only set
 * on return events.
 */
public record LendingEvent(LendingAction action, Long copyId, Long memberId, Instant dueAt, Instant checkedOutAt,
        CopyCondition condition) {

    public LendingEvent(LendingAction action, Long copyId, Long memberId, Instant dueAt, Instant checkedOutAt) {
        this(action, copyId, memberId, dueAt, checkedOutAt, null);
    }

    public static LendingEvent returned(Long copyId, Long memberId, CopyCondition condition) {
        return new LendingEvent(LendingAction.RETURN, copyId, memberId, null, null, condition);
    }

    public LendingEvent(LendingAction action, Long copyId, Long memberId, Instant dueAt) {
        this(action, copyId, memberId, dueAt, null);
    }

    public LendingEvent(LendingAction action, Long copyId, Long memberId) {
        this(action, copyId, memberId, null, null, null);
    }
}
