package com.example.library.lending;

import com.example.library.constants.LoanPeriodConstants;
import com.example.library.exception.InvalidFieldException;

import org.springframework.stereotype.Component;

/**
 * Loan period rule: the default, minimum and maximum number of days, read from
 * {@link LendingRulesProperties} ({@code library.lending.loan} in application.yml).
 */
@Component
public class LoanPeriodPolicy {

    private final int defaultDays;
    private final int minDays;
    private final int maxDays;

    public LoanPeriodPolicy(LendingRulesProperties properties) {
        LendingRulesProperties.LoanRule loan = properties.getLoan();
        this.defaultDays = loan.getDefaultDays();
        this.minDays = loan.getMinDays();
        this.maxDays = loan.getMaxDays();
        if (minDays > maxDays || defaultDays < minDays || defaultDays > maxDays) {
            throw new IllegalStateException("Inconsistent loan period configuration: default=" + defaultDays
                    + " min=" + minDays + " max=" + maxDays);
        }
    }

    /** A missing period is acceptable (the default applies); a given one must lie within the limits. */
    public boolean accepts(Long requestedDays) {
        return requestedDays == null || (requestedDays >= minDays && requestedDays <= maxDays);
    }

    public String rule() {
        return LoanPeriodConstants.LOAN_DAYS_RANGE_MESSAGE.formatted(minDays, maxDays);
    }

    public long resolveDays(Long requestedDays) {
        if (!accepts(requestedDays)) {
            throw new InvalidFieldException(LoanPeriodConstants.FIELD_LOAN_DAYS, rule());
        }
        return requestedDays == null ? defaultDays : requestedDays;
    }
}
