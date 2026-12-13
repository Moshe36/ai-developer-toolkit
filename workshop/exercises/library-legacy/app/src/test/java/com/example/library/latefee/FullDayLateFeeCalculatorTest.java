package com.example.library.latefee;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.library.overdue.FullDaysOverdueCalculator;

import org.junit.jupiter.api.Test;

class FullDayLateFeeCalculatorTest {

    private static final Instant DUE = Instant.parse("2026-12-01T10:00:00Z");

    private final FullDayLateFeeCalculator calculator = new FullDayLateFeeCalculator(new LateFeeProperties(),
            new FullDaysOverdueCalculator());

    @Test
    void onTimeReturnHasNoFee() {
        assertThat(calculator.calculate(DUE, DUE.minusSeconds(5))).isEqualByComparingTo("0.00");
        assertThat(calculator.calculate(DUE, DUE)).isEqualByComparingTo("0.00");
    }

    @Test
    void lessThanFullDayLateHasNoFee() {
        assertThat(calculator.calculate(DUE, DUE.plusSeconds(86_399))).isEqualByComparingTo("0.00");
    }

    @Test
    void chargesQuarterPerFullDay() {
        assertThat(calculator.calculate(DUE, DUE.plusSeconds(86_400))).isEqualByComparingTo("0.25");
        assertThat(calculator.calculate(DUE, DUE.plusSeconds(3 * 86_400L + 18_000))).isEqualByComparingTo("0.75");
    }

    @Test
    void feeIsCappedAtTen() {
        assertThat(calculator.calculate(DUE, DUE.plusSeconds(40 * 86_400L))).isEqualByComparingTo("10.00");
        assertThat(calculator.calculate(DUE, DUE.plusSeconds(400 * 86_400L))).isEqualByComparingTo("10.00");
    }

    @Test
    void feeKeepsTwoDecimals() {
        assertThat(calculator.calculate(DUE, DUE.plusSeconds(86_400)).scale()).isEqualTo(2);
    }

    @Test
    void rateAndCapComeFromProperties() {
        LateFeeProperties properties = new LateFeeProperties();
        properties.setRatePerDay(new BigDecimal("1.00"));
        properties.setMaxFee(new BigDecimal("2.50"));
        FullDayLateFeeCalculator custom = new FullDayLateFeeCalculator(properties, new FullDaysOverdueCalculator());

        assertThat(custom.calculate(DUE, DUE.plusSeconds(2 * 86_400L))).isEqualByComparingTo("2.00");
        assertThat(custom.calculate(DUE, DUE.plusSeconds(5 * 86_400L))).isEqualByComparingTo("2.50");
    }
}
