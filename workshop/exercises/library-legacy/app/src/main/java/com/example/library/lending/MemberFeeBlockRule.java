package com.example.library.lending;

/**
 * Contract of the rule that stops a member who owes too much in late fees from borrowing more. One implementation
 * enforces it, the other is selected when {@code library.lending.fee-limit.enabled} is false.
 */
public interface MemberFeeBlockRule {

    boolean enabled();

    /** Whether the member's current balance is at or above the fee limit; always false while the rule is switched off. */
    boolean isBlocked(Long memberId);

    void verifyNotBlocked(Long memberId);
}
