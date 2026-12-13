package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import com.example.library.domain.Copy;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;

import org.junit.jupiter.api.Test;

class ConfiguredRenewalPolicyTest {

    private final Instant due = Instant.parse("2026-12-17T08:51:55Z");
    private final ConfiguredRenewalPolicy policy = new ConfiguredRenewalPolicy(LendingRulesProperties.defaults());

    private Copy copy(int renewals, Instant dueAt) {
        Copy copy = new Copy();
        copy.setId(4L);
        copy.setRenewals(renewals);
        copy.setDueAt(dueAt);
        return copy;
    }

    @Test
    void extendsByFourteenDaysFromCurrentDueDate() {
        assertThat(policy.extendedDueAt(copy(0, due))).isEqualTo(Instant.parse("2026-12-31T08:51:55Z"));
    }

    @Test
    void allowsTwoRenewalsAndRefusesTheThird() {
        assertThatCode(() -> policy.verifyRenewable(copy(0, due), due.minusSeconds(60))).doesNotThrowAnyException();
        assertThatCode(() -> policy.verifyRenewable(copy(1, due), due.minusSeconds(60))).doesNotThrowAnyException();
        assertThatThrownBy(() -> policy.verifyRenewable(copy(2, due), due.minusSeconds(60)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.RENEWAL_LIMIT_REACHED));
    }

    @Test
    void overdueOnlyOnceDueDateIsStrictlyPast() {
        assertThatCode(() -> policy.verifyRenewable(copy(0, due), due)).doesNotThrowAnyException();
        assertThatThrownBy(() -> policy.verifyRenewable(copy(0, due), due.plusSeconds(1)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.LOAN_OVERDUE));
    }

    @Test
    void limitComesFromConfiguration() {
        LendingRulesProperties properties = LendingRulesProperties.defaults();
        properties.getRenewal().setMaxRenewals(1);
        properties.getRenewal().setExtensionDays(7);
        ConfiguredRenewalPolicy custom = new ConfiguredRenewalPolicy(properties);

        assertThat(custom.extendedDueAt(copy(0, due))).isEqualTo(Instant.parse("2026-12-24T08:51:55Z"));
        assertThatThrownBy(() -> custom.verifyRenewable(copy(1, due), due.minusSeconds(1)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.RENEWAL_LIMIT_REACHED));
    }
}