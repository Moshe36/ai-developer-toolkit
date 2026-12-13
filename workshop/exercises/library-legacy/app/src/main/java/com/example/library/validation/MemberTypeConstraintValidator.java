package com.example.library.validation;

import com.example.library.membertype.MemberTypeResolver;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class MemberTypeConstraintValidator implements ConstraintValidator<ValidMemberType, String> {

    private final MemberTypeResolver resolver = new MemberTypeResolver();

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return resolver.accepts(value);
    }
}
