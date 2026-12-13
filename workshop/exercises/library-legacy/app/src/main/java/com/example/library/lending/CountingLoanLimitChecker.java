package com.example.library.lending;

import com.example.library.domain.MemberType;
import com.example.library.service.CopyService;

/**
 * Counts the member's {@code CHECKED_OUT} copies through {@link CopyService} and hands the count to the active
 * {@link LoanLimitRule} (legacy or V2).
 */
public class CountingLoanLimitChecker implements LoanLimitChecker {

    private final CopyService copyService;
    private final LoanLimitRule rule;

    public CountingLoanLimitChecker(CopyService copyService, LoanLimitRule rule) {
        this.copyService = copyService;
        this.rule = rule;
    }

    @Override
    public void verifyCanBorrowAnother(Long memberId) {
        rule.verifyCanBorrowAnother(memberId, copyService.countCheckedOutBy(memberId));
    }

    @Override
    public void verifyCanBorrowAnother(Long memberId, MemberType type) {
        rule.verifyCanBorrowAnother(memberId, type, copyService.countCheckedOutBy(memberId));
    }
}
