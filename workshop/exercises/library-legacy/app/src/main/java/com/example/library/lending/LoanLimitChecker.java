package com.example.library.lending;

import com.example.library.domain.MemberType;

/**
 * Checks whether a member may borrow one more copy, counting the copies the member currently has on loan.
 */
public interface LoanLimitChecker {

    void verifyCanBorrowAnother(Long memberId);

    /** Same check against the limit of the member's type. */
    void verifyCanBorrowAnother(Long memberId, MemberType type);
}
