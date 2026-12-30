package com.example.library.popular;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** Both days are inclusive; {@code from} and {@code until} are the UTC instants the query uses ({@code until} is exclusive). */
public record PopularBooksRange(LocalDate start, LocalDate end, Instant from, Instant until) {

    public static PopularBooksRange ofInclusiveDays(LocalDate start, LocalDate end) {
        return new PopularBooksRange(start, end, start.atStartOfDay().toInstant(ZoneOffset.UTC),
                end.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC));
    }
}
