package com.example.library.lending;

import java.math.BigDecimal;

import com.example.library.latefee.LateFeeUtils;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** Reads the replacement fee from {@code library.lending.lost-copy.replacement-fee} (15.00), at two decimals. */
@Component
public class ConfiguredReplacementFeePolicy implements ReplacementFeePolicy {

    private final BigDecimal fee;

    public ConfiguredReplacementFeePolicy() {
        this(LendingRulesProperties.defaults());
    }

    @Autowired
    public ConfiguredReplacementFeePolicy(LendingRulesProperties properties) {
        this.fee = LateFeeUtils.roundFee(properties.getLostCopy().getReplacementFee());
    }

    @Override
    public BigDecimal replacementFee() {
        return fee;
    }
}
