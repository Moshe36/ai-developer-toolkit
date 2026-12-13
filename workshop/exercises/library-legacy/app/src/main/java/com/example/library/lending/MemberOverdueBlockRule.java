package com.example.library.lending;

import java.time.Instant;

/**
 * Contract of the rule that stops a member with overdue copies from borrowing more. One implementation enforces it,
 * the other is selected when {@code library.lending.overdue-block.enabled} is false.
 */
public interface MemberOverdueBlockRule {

    boolean enabled();

    /** Whether the member is blocked at {@code now}; always false while the rule is switched off. */
    boolean isBlocked(Long memberId, Instant now);

    void verifyNotBlocked(Long memberId, Instant now);
}