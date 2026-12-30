package com.example.library.latefee;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.library.constants.LateFeeConstants;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Active only with {@code library.late-fee.enabled=false}: every return records a fee of 0.00. */
@Component
@ConditionalOnProperty(name = LateFeeConstants.ENABLED_PROPERTY, havingValue = "false")
public class NoLateFeeCalculator implements LateFeeCalculator {

    @Override
    public BigDecimal calculate(Instant dueAt, Instant returnedAt) {
        return LateFeeConstants.NO_FEE;
    }
}
