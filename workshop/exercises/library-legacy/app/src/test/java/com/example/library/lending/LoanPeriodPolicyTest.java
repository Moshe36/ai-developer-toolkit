package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;

import org.junit.jupiter.api.Test;

class LoanPeriodPolicyTest {

    private final LoanPeriodPolicy policy = new LoanPeriodPolicy(LendingRulesProperties.defaults());

    @Test
    void missingPeriodUsesDefault() {
        assertThat(policy.resolveDays(null)).isEqualTo(14L);
    }

    @Test
    void boundsAreInclusive() {
        assertThat(policy.resolveDays(1L)).isEqualTo(1L);
        assertThat(policy.resolveDays(28L)).isEqualTo(28L);
    }

    @Test
    void outsideBoundsIsValidationFailureOnLoanDays() {
        assertThatThrownBy(() -> policy.resolveDays(29L)).isInstanceOfSatisfying(LibraryException.class, e -> {
            assertThat(e.getCode()).isEqualTo(ErrorCode.VALIDATION_FAILED);
            assertThat(e.getField()).isEqualTo("loanDays");
            assertThat(e.getMessage()).isEqualTo("Field 'loanDays' must be between 1 and 28 days.");
        });
        assertThat(policy.accepts(0L)).isFalse();
    }

    @Test
    void limitsComeFromProperties() {
        LendingRulesProperties properties = LendingRulesProperties.defaults();
        properties.getLoan().setMaxDays(10);
        properties.getLoan().setDefaultDays(5);
        LoanPeriodPolicy custom = new LoanPeriodPolicy(properties);

        assertThat(custom.resolveDays(null)).isEqualTo(5L);
        assertThat(custom.accepts(11L)).isFalse();
        assertThat(custom.rule()).isEqualTo("must be between 1 and 10 days");
    }

    @Test
    void inconsistentConfigurationIsRejected() {
        LendingRulesProperties properties = LendingRulesProperties.defaults();
        properties.getLoan().setDefaultDays(40);

        assertThatThrownBy(() -> new LoanPeriodPolicy(properties)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void dueDateAddsWholeDays() {
        assertThat(new DaysDueDateCalculator().dueAt(Instant.parse("2026-12-03T08:51:55Z"), 14))
                .isEqualTo(Instant.parse("2026-12-17T08:51:55Z"));
    }
}
