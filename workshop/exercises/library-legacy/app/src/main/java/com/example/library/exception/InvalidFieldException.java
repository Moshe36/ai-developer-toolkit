package com.example.library.exception;

public class InvalidFieldException extends LibraryException {

    public InvalidFieldException(String field, String rule) {
        super(ErrorCode.VALIDATION_FAILED, "Field '%s' %s.".formatted(field, rule), field);
    }
}
