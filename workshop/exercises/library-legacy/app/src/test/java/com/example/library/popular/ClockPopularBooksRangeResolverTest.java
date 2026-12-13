package com.example.library.popular;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import com.example.library.exception.ErrorCode;
import com.example.library.exception.InvalidFieldException;

import org.junit.jupiter.api.Test;

class ClockPopularBooksRangeResolverTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-03T23:59:59Z"), ZoneOffset.UTC);
    private final ClockPopularBooksRangeResolver resolver = new ClockPopularBooksRangeResolver(clock,
            new PopularBooksProperties());

    @Test
    void bothDatesDefaultToTheLastThirtyDaysEndingToday() {
        PopularBooksRange range = resolver.resolve(new PopularBooksQuery(null, null));

        assertThat(range.end()).isEqualTo(LocalDate.parse("2026-12-03"));
        assertThat(range.start()).isEqualTo(LocalDate.parse("2026-11-03"));
        assertThat(range.from()).isEqualTo(Instant.parse("2026-11-03T00:00:00Z"));
        assertThat(range.until()).isEqualTo(Instant.parse("2026-12-04T00:00:00Z"));
    }

    @Test
    void startDefaultsToThirtyDaysBeforeAGivenEnd() {
        PopularBooksRange range = resolver.resolve(new PopularBooksQuery(null, LocalDate.parse("2026-03-31")));

        assertThat(range.start()).isEqualTo(LocalDate.parse("2026-03-01"));
        assertThat(range.until()).isEqualTo(Instant.parse("2026-04-01T00:00:00Z"));
    }

    @Test
    void aSingleDayRangeIsAllowed() {
        LocalDate day = LocalDate.parse("2026-05-05");

        PopularBooksRange range = resolver.resolve(new PopularBooksQuery(day, day));

        assertThat(range.from()).isEqualTo(Instant.parse("2026-05-05T00:00:00Z"));
        assertThat(range.until()).isEqualTo(Instant.parse("2026-05-06T00:00:00Z"));
    }

    @Test
    void startAfterEndIsAValidationErrorOnStart() {
        assertThatThrownBy(() -> resolver
                .resolve(new PopularBooksQuery(LocalDate.parse("2026-05-06"), LocalDate.parse("2026-05-05"))))
                .isInstanceOfSatisfying(InvalidFieldException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo(ErrorCode.VALIDATION_FAILED);
                    assertThat(ex.getField()).isEqualTo("start");
                });
    }

    @Test
    void aStartAfterTheDefaultEndIsRejectedToo() {
        assertThatThrownBy(() -> resolver.resolve(new PopularBooksQuery(LocalDate.parse("2026-12-04"), null)))
                .isInstanceOf(InvalidFieldException.class);
    }
}
