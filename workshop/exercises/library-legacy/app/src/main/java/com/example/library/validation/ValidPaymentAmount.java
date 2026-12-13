package com.example.library.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/** A payment amount greater than 0 with at most 2 decimal places; a missing amount is left to {@code @NotNull}. */
@Documented
@Constraint(validatedBy = PaymentAmountConstraintValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPaymentAmount {

    String message() default "must be a valid payment amount";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
