package com.example.library.lending;

import com.example.library.service.CopyService;

/**
 * Creates the {@link LoanLimitChecker} used by the checkout flow: a {@link CountingLoanLimitChecker} over the given
 * {@link LoanLimitRule}.
 */
public final class LoanLimitCheckerFactory {

    private LoanLimitCheckerFactory() {
    }

    public static LoanLimitChecker counting(CopyService copyService, LoanLimitRule rule) {
        return new CountingLoanLimitChecker(copyService, rule);
    }
}
