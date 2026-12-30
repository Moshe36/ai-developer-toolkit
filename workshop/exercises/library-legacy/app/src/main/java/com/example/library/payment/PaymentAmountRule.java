package com.example.library.payment;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.Predicate;

/** Rule table for a payment amount; the request validator and the record processor both read it. */
public enum PaymentAmountRule {

    POSITIVE("must be greater than 0", amount -> amount.signum() > 0),
    AT_MOST_TWO_DECIMALS("must have at most " + PaymentConstants.AMOUNT_SCALE + " decimal places",
            amount -> amount.stripTrailingZeros().scale() <= PaymentConstants.AMOUNT_SCALE);

    private final String message;
    private final Predicate<BigDecimal> satisfiedBy;

    PaymentAmountRule(String message, Predicate<BigDecimal> satisfiedBy) {
        this.message = message;
        this.satisfiedBy = satisfiedBy;
    }

    public String message() {
        return message;
    }

    public boolean isSatisfiedBy(BigDecimal amount) {
        return satisfiedBy.test(amount);
    }

    /** The first rule in declaration order that the amount breaks, if any. */
    public static Optional<PaymentAmountRule> firstViolation(BigDecimal amount) {
        return Arrays.stream(values()).filter(rule -> !rule.isSatisfiedBy(amount)).findFirst();
    }
}
