package com.example.library.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST),
    INVALID_PARAMETER(HttpStatus.BAD_REQUEST),
    NOT_FOUND(HttpStatus.NOT_FOUND),
    EMAIL_ALREADY_USED(HttpStatus.CONFLICT),
    ISBN_ALREADY_USED(HttpStatus.CONFLICT),
    BOOK_HAS_COPIES(HttpStatus.CONFLICT),
    MEMBER_HAS_CHECKED_OUT_COPIES(HttpStatus.CONFLICT),
    COPY_NOT_AVAILABLE(HttpStatus.CONFLICT),
    COPY_NOT_CHECKED_OUT(HttpStatus.CONFLICT),
    COPY_RETIRED(HttpStatus.CONFLICT),
    COPY_HELD(HttpStatus.CONFLICT),
    LOAN_LIMIT_REACHED(HttpStatus.CONFLICT),
    RENEWAL_LIMIT_REACHED(HttpStatus.CONFLICT),
    LOAN_OVERDUE(HttpStatus.CONFLICT),
    MEMBER_HAS_OVERDUE_COPIES(HttpStatus.CONFLICT),
    MEMBER_FEE_LIMIT_REACHED(HttpStatus.CONFLICT),
    COPY_AVAILABLE(HttpStatus.CONFLICT),
    ALREADY_RESERVED(HttpStatus.CONFLICT),
    MEMBERSHIP_EXPIRED(HttpStatus.CONFLICT),
    PAYMENT_EXCEEDS_BALANCE(HttpStatus.CONFLICT);

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
