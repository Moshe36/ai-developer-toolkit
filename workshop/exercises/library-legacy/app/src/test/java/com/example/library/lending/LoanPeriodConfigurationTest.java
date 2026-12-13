package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class LoanPeriodConfigurationTest {

    @Autowired
    LendingRulesProperties properties;

    @Autowired
    LoanPeriodPolicy policy;

    @Autowired
    DueDateCalculator calculator;

    @Test
    void applicationYmlBindsTheLoanRule() {
        assertThat(properties.getLoan().getDefaultDays()).isEqualTo(14);
        assertThat(properties.getLoan().getMinDays()).isEqualTo(1);
        assertThat(properties.getLoan().getMaxDays()).isEqualTo(28);
    }

    @Autowired
    LoanLimitPolicy limitPolicy;

    @Test
    void applicationYmlBindsTheMemberLimit() {
        assertThat(properties.getMemberLimit().getMaxCheckedOut()).isEqualTo(5);
        assertThat(limitPolicy.maxCheckedOut()).isEqualTo(5);
    }

    @Test
    void policyAndCalculatorBeansUseTheBoundRule() {
        assertThat(policy.resolveDays(null)).isEqualTo(14L);
        assertThat(policy.accepts(28L)).isTrue();
        assertThat(policy.accepts(29L)).isFalse();
        assertThat(calculator).isInstanceOf(DaysDueDateCalculator.class);
    }
}
