package com.example.library.lending;

import com.example.library.domain.MemberType;

/**
 * Member loan limit contract, implemented by {@link LoanLimitPolicy}.
 */
public interface LoanLimitRule {

    int maxCheckedOut();

    boolean allowsAnother(long checkedOutNow);

    boolean isWithinLimit(long checkedOutNow);

    void verifyCanBorrowAnother(Long memberId, long checkedOutNow);

    /** The limit of a member type; the methods above are the {@code STANDARD} limit. */
    int maxCheckedOut(MemberType type);

    boolean allowsAnother(MemberType type, long checkedOutNow);

    boolean isWithinLimit(MemberType type, long checkedOutNow);

    void verifyCanBorrowAnother(Long memberId, MemberType type, long checkedOutNow);
}
