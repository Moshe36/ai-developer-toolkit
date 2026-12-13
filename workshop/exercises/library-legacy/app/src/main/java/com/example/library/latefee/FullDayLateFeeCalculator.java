package com.example.library.latefee;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.library.constants.LateFeeConstants;
import com.example.library.overdue.OverdueCalculator;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Rate per full 24-hour day past {@code dueAt}, capped at the maximum fee; nothing for under a day late. */
@Component
@ConditionalOnProperty(name = LateFeeConstants.ENABLED_PROPERTY, havingValue = "true", matchIfMissing = true)
public class FullDayLateFeeCalculator implements LateFeeCalculator {

    private final LateFeeProperties properties;
    private final OverdueCalculator overdue;

    public FullDayLateFeeCalculator(LateFeeProperties properties, OverdueCalculator overdue) {
        this.properties = properties;
        this.overdue = overdue;
    }

    @Override
    public BigDecimal calculate(Instant dueAt, Instant returnedAt) {
        long days = overdue.daysOverdue(dueAt, returnedAt);
        return LateFeeUtils.capped(properties.getRatePerDay(), days, properties.getMaxFee());
    }
}
