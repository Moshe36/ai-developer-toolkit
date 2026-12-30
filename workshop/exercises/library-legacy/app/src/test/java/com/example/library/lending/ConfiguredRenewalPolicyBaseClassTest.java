package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.time.Instant;

import com.example.library.domain.CopyStatus;
import com.example.library.exception.ErrorCode;

import org.junit.jupiter.api.Test;

class ConfiguredRenewalPolicyBaseClassTest extends AbstractRenewalTestBase {

    private final Instant dueDate = Instant.parse("2026-12-17T08:51:55Z");

    private ConfiguredRenewalPolicy defaultPolicy() {
        return new ConfiguredRenewalPolicy(LendingRulesProperties.defaults());
    }

    @Test
    void extensionIsFourteenDaysFromTheCurrentDueDate() {
        assertThat(defaultPolicy().extendedDueAt(buildCopy(CopyStatus.CHECKED_OUT, 1, dueDate)))
                .isEqualTo(Instant.parse("2026-12-31T08:51:55Z"));
    }

    @Test
    void secondRenewalIsAllowedButThirdIsNot() {
        ConfiguredRenewalPolicy policy = defaultPolicy();
        Instant now = dueDate.minusSeconds(5);

        assertThatCode(() -> policy.verifyRenewable(buildCopy(CopyStatus.CHECKED_OUT, 1, dueDate), now))
                .doesNotThrowAnyException();
        assertRefusedWith(() -> policy.verifyRenewable(buildCopy(CopyStatus.CHECKED_OUT, 2, dueDate), now),
                ErrorCode.RENEWAL_LIMIT_REACHED);
    }

    @Test
    void oneSecondPastDueIsOverdueButDueNowIsNot() {
        ConfiguredRenewalPolicy policy = defaultPolicy();

        assertThatCode(() -> policy.verifyRenewable(buildCopy(CopyStatus.CHECKED_OUT, 0, dueDate), dueDate))
                .doesNotThrowAnyException();
        assertRefusedWith(
                () -> policy.verifyRenewable(buildCopy(CopyStatus.CHECKED_OUT, 0, dueDate), dueDate.plusSeconds(1)),
                ErrorCode.LOAN_OVERDUE);
    }

    @Test
    void customLimitAndExtensionAreHonoured() {
        LendingRulesProperties properties = LendingRulesProperties.defaults();
        properties.getRenewal().setMaxRenewals(3);
        properties.getRenewal().setExtensionDays(1);
        ConfiguredRenewalPolicy policy = new ConfiguredRenewalPolicy(properties);

        assertThat(policy.extendedDueAt(buildCopy(CopyStatus.CHECKED_OUT, 2, dueDate)))
                .isEqualTo(Instant.parse("2026-12-18T08:51:55Z"));
        assertThatCode(() -> policy.verifyRenewable(buildCopy(CopyStatus.CHECKED_OUT, 2, dueDate), fixedNow))
                .doesNotThrowAnyException();
        assertRefusedWith(() -> policy.verifyRenewable(buildCopy(CopyStatus.CHECKED_OUT, 3, dueDate), fixedNow),
                ErrorCode.RENEWAL_LIMIT_REACHED);
    }
}
