package com.example.library.popular;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class PopularBooksListenersTest {

    private final PopularBooksRange range = PopularBooksRange.ofInclusiveDays(LocalDate.parse("2026-11-01"),
            LocalDate.parse("2026-11-30"));
    private final PopularBooksIntegrityListener integrity = new PopularBooksIntegrityListener(
            new PopularBooksOrdering());

    private PopularBooksReportedEvent event(PopularBookView... rows) {
        return new PopularBooksReportedEvent(range, List.of(rows));
    }

    @Test
    void acceptsAnOrderedReportAndAnEmptyOne() {
        assertThatCode(() -> integrity.onReported(event())).doesNotThrowAnyException();
        assertThatCode(() -> integrity.onReported(event(new PopularBookView(1L, "Dune", "F", 7, 0),
                new PopularBookView(2L, "Emma", "J", 4, 1), new PopularBookView(3L, "Zorba", "N", 4, 0))))
                .doesNotThrowAnyException();
        assertThatCode(() -> new PopularBooksAuditListener().onReported(event())).doesNotThrowAnyException();
    }

    @Test
    void refusesRowsWithoutLoansOrOutOfOrder() {
        assertThatThrownBy(() -> integrity.onReported(event(new PopularBookView(1L, "Dune", "F", 0, 0))))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> integrity.onReported(event(new PopularBookView(1L, "Dune", "F", 1, 0),
                new PopularBookView(2L, "Emma", "J", 4, 0)))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> integrity.onReported(event(new PopularBookView(2L, "Emma", "J", 4, 0),
                new PopularBookView(1L, "Dune", "F", 4, 0)))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refusesAReversedRange() {
        PopularBooksRange reversed = new PopularBooksRange(LocalDate.parse("2026-11-30"),
                LocalDate.parse("2026-11-01"), range.from(), range.until());

        assertThatThrownBy(() -> integrity.onReported(new PopularBooksReportedEvent(reversed, List.of())))
                .isInstanceOf(IllegalStateException.class);
    }
}