package com.example.library.validation;

import com.example.library.lending.LendingRulesProperties;
import com.example.library.lending.LoanPeriodPolicy;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import org.springframework.beans.factory.ObjectProvider;

public class LoanDaysConstraintValidator implements ConstraintValidator<ValidLoanDays, Long> {

    private final ObjectProvider<LendingRulesProperties> propertiesProvider;

    public LoanDaysConstraintValidator(ObjectProvider<LendingRulesProperties> propertiesProvider) {
        this.propertiesProvider = propertiesProvider;
    }

    @Override
    public boolean isValid(Long value, ConstraintValidatorContext context) {
        LoanPeriodPolicy policy = new LoanPeriodPolicy(
                propertiesProvider.getIfAvailable(LendingRulesProperties::defaults));
        if (policy.accepts(value)) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(policy.rule()).addConstraintViolation();
        return false;
    }
}
