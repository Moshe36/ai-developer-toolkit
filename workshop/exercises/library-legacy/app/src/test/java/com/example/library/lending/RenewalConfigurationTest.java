package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import com.example.library.domain.CopyStatus;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class RenewalConfigurationTest {

    @Autowired
    LendingRulesProperties properties;

    @Autowired
    RenewalPolicy policy;

    @Test
    void applicationYmlBindsTheRenewalRule() {
        assertThat(properties.getRenewal().getMaxRenewals()).isEqualTo(2);
        assertThat(properties.getRenewal().getExtensionDays()).isEqualTo(14);
    }

    @Test
    void applicationYmlBindsTheRenewActionRule() {
        LendingRulesProperties.ActionRule rule = properties.getActions().get(LendingAction.RENEW);
        assertThat(rule.getRequiredStatus()).isEqualTo(CopyStatus.CHECKED_OUT);
        assertThat(rule.getResultingStatus()).isEqualTo(CopyStatus.CHECKED_OUT);
    }

    @Test
    void policyBeanUsesTheBoundRule() {
        com.example.library.domain.Copy copy = new com.example.library.domain.Copy();
        copy.setDueAt(Instant.parse("2026-12-17T08:51:55Z"));
        assertThat(policy).isInstanceOf(ConfiguredRenewalPolicy.class);
        assertThat(policy.extendedDueAt(copy)).isEqualTo(Instant.parse("2026-12-31T08:51:55Z"));
    }
}