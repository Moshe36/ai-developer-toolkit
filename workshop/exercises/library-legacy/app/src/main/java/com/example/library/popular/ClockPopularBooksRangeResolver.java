package com.example.library.popular;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

import com.example.library.exception.InvalidFieldException;

import org.springframework.stereotype.Component;

/**
 * {@code end} defaults to today (UTC, from the {@link Clock} bean) and {@code start} to
 * {@code library.popular.default-range-days} before {@code end}; a start after the end is a validation error on
 * {@code start}.
 */
@Component
public class ClockPopularBooksRangeResolver implements PopularBooksRangeResolver {

    private final Clock clock;
    private final PopularBooksProperties properties;

    public ClockPopularBooksRangeResolver(Clock clock, PopularBooksProperties properties) {
        this.clock = clock;
        this.properties = properties;
    }

    @Override
    public PopularBooksRange resolve(PopularBooksQuery query) {
        LocalDate end = query.end() != null ? query.end() : LocalDate.now(clock.withZone(ZoneOffset.UTC));
        LocalDate start = query.start() != null ? query.start() : end.minusDays(properties.getDefaultRangeDays());
        if (start.isAfter(end)) {
            throw new InvalidFieldException(PopularBooksConstants.FIELD_START,
                    PopularBooksConstants.START_AFTER_END_RULE);
        }
        return PopularBooksRange.ofInclusiveDays(start, end);
    }
}
