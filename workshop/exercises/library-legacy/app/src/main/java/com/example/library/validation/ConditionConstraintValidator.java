package com.example.library.validation;

import com.example.library.condition.ConditionResolver;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ConditionConstraintValidator implements ConstraintValidator<ValidCondition, String> {

    private final ConditionResolver resolver = new ConditionResolver();

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return resolver.accepts(value);
    }
}