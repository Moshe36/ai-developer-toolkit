package com.example.library.validation;

import java.time.Clock;
import java.time.Year;

import com.example.library.constants.BookConstants;

public class PublicationYearPolicy {

    private final Clock clock;

    public PublicationYearPolicy(Clock clock) {
        this.clock = clock;
    }

    /** A missing year is acceptable; a given one must have four digits and not lie in the future. */
    public boolean accepts(Integer year) {
        if (year == null) {
            return true;
        }
        return year >= BookConstants.MIN_PUBLICATION_YEAR && year <= Year.now(clock).getValue();
    }
}
