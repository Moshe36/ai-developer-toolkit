package com.example.library.validation;

import com.example.library.membership.ExpiresAtText;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Checks the format only; that the instant lies in the future is decided against the clock by the policy. */
public class ExpiresAtConstraintValidator implements ConstraintValidator<ValidExpiresAt, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return value == null || ExpiresAtText.tryParse(value).isPresent();
    }
}
