package com.example.library.validation;

import java.time.Clock;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import org.springframework.beans.factory.ObjectProvider;

public class PublicationYearConstraintValidator implements ConstraintValidator<ValidPublicationYear, Integer> {

    private final ObjectProvider<Clock> clockProvider;

    public PublicationYearConstraintValidator(ObjectProvider<Clock> clockProvider) {
        this.clockProvider = clockProvider;
    }

    @Override
    public boolean isValid(Integer value, ConstraintValidatorContext context) {
        return new PublicationYearPolicy(clockProvider.getIfAvailable(Clock::systemUTC)).accepts(value);
    }
}
