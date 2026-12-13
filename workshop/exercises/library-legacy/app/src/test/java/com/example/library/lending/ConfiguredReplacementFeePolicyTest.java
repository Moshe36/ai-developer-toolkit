package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class ConfiguredReplacementFeePolicyTest {

    @Test
    void defaultsToFifteen() {
        assertThat(new ConfiguredReplacementFeePolicy().replacementFee()).isEqualTo(new BigDecimal("15.00"));
    }

    @Test
    void readsConfiguredFeeAtTwoDecimals() {
        LendingRulesProperties properties = new LendingRulesProperties();
        properties.getLostCopy().setReplacementFee(new BigDecimal("22.5"));

        assertThat(new ConfiguredReplacementFeePolicy(properties).replacementFee())
                .isEqualTo(new BigDecimal("22.50"));
    }
}
