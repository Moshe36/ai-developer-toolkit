package com.example.library.lending;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import com.example.library.constants.RenewalConstants;
import com.example.library.domain.Copy;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;

import org.springframework.stereotype.Component;

/**
 * Renewal rule: how many times a loan may be renewed and by how many days, read from
 * {@link LendingRulesProperties} ({@code library.lending.renewal} in application.yml). A loan counts as overdue
 * once its due date is strictly before the current time, the same comparison the overdue report uses.
 */
@Component
public class ConfiguredRenewalPolicy implements RenewalPolicy {

    private final int maxRenewals;
    private final int extensionDays;

    public ConfiguredRenewalPolicy(LendingRulesProperties properties) {
        LendingRulesProperties.RenewalRule renewal = properties.getRenewal();
        this.maxRenewals = renewal.getMaxRenewals();
        this.extensionDays = renewal.getExtensionDays();
        if (maxRenewals < 0 || extensionDays < 1) {
            throw new IllegalStateException("Inconsistent renewal configuration: max-renewals=" + maxRenewals
                    + " extension-days=" + extensionDays);
        }
    }

    @Override
    public void verifyRenewable(Copy copy, Instant now) {
        if (copy.getRenewals() >= maxRenewals) {
            throw new StateConflictException(ErrorCode.RENEWAL_LIMIT_REACHED,
                    RenewalConstants.RENEWAL_LIMIT_MESSAGE.formatted(copy.getId(), maxRenewals), null);
        }
        if (copy.getDueAt().isBefore(now)) {
            throw new StateConflictException(ErrorCode.LOAN_OVERDUE,
                    RenewalConstants.LOAN_OVERDUE_MESSAGE.formatted(copy.getId()), null);
        }
    }

    @Override
    public Instant extendedDueAt(Copy copy) {
        return copy.getDueAt().plus(extensionDays, ChronoUnit.DAYS);
    }
}