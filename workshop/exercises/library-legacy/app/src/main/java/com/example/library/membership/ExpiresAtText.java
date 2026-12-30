package com.example.library.membership;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Optional;

import com.example.library.exception.InvalidFieldException;

/** The request carries {@code expiresAt} as text so that an unreadable value is a validation error on that field. */
public final class ExpiresAtText {

    private ExpiresAtText() {
    }

    public static Optional<Instant> tryParse(String text) {
        try {
            return Optional.of(Instant.parse(text));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    public static Instant parse(String text) {
        return tryParse(text).orElseThrow(() -> new InvalidFieldException(MembershipConstants.FIELD_EXPIRES_AT,
                MembershipConstants.EXPIRES_AT_FORMAT_RULE));
    }
}
