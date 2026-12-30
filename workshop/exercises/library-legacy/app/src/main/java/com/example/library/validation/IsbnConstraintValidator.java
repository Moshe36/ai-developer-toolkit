package com.example.library.validation;

import com.example.library.isbn.IsbnUtils;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class IsbnConstraintValidator implements ConstraintValidator<ValidIsbn, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return value == null || IsbnUtils.isValid(value);
    }
}
