package com.example.library.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class PaymentAmountRuleTest {

    @Test
    void zeroAndNegativeBreakThePositiveRule() {
        assertThat(PaymentAmountRule.firstViolation(new BigDecimal("0"))).contains(PaymentAmountRule.POSITIVE);
        assertThat(PaymentAmountRule.firstViolation(new BigDecimal("0.00"))).contains(PaymentAmountRule.POSITIVE);
        assertThat(PaymentAmountRule.firstViolation(new BigDecimal("-1.50"))).contains(PaymentAmountRule.POSITIVE);
    }

    @Test
    void moreThanTwoDecimalsBreaksThePrecisionRule() {
        assertThat(PaymentAmountRule.firstViolation(new BigDecimal("0.755"))).contains(PaymentAmountRule.AT_MOST_TWO_DECIMALS);
    }

    @Test
    void trailingZerosAndWholeNumbersAreFine() {
        for (String amount : new String[] { "0.75", "1", "1.5", "2.500", "1E+1", "0.01" }) {
            assertThat(PaymentAmountRule.firstViolation(new BigDecimal(amount))).isEmpty();
        }
    }
}
