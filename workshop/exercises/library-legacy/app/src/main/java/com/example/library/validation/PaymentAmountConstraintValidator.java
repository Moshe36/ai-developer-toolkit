package com.example.library.validation;

import java.math.BigDecimal;

import com.example.library.payment.PaymentAmountRule;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class PaymentAmountConstraintValidator implements ConstraintValidator<ValidPaymentAmount, BigDecimal> {

    @Override
    public boolean isValid(BigDecimal value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        return PaymentAmountRule.firstViolation(value).map(rule -> {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(rule.message()).addConstraintViolation();
            return false;
        }).orElse(true);
    }
}
