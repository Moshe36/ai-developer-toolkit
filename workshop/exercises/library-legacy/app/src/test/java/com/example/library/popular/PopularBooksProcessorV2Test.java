package com.example.library.popular;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import com.example.library.reservation.ReservationRepository;

import org.junit.jupiter.api.Test;

class PopularBooksProcessorV2Test {

    private final PopularBooksRepository loans = mock(PopularBooksRepository.class);
    private final ReservationRepository reservations = mock(ReservationRepository.class);
    private final PopularBooksProcessorV2 processor = new PopularBooksProcessorV2(loans, reservations,
            new PopularBooksOrdering());
    private final PopularBooksRange range = PopularBooksRange.ofInclusiveDays(LocalDate.parse("2026-11-01"),
            LocalDate.parse("2026-11-30"));

    @Test
    void givesTheSameReportAsTheLegacyProcessor() {
        when(loans.countLoansByBook(range.from(), range.until())).thenReturn(List.of(
                new PopularBookLoanCount(3L, "Zorba", "N. Kazantzakis", 4),
                new PopularBookLoanCount(1L, "Dune", "Frank Herbert", 7),
                new PopularBookLoanCount(2L, "Emma", "Jane Austen", 4)));
        when(reservations.countByBookId(1L)).thenReturn(2L);

        List<PopularBookView> rows = processor.process(new PopularBooksCommand(range));

        assertThat(rows).containsExactly(new PopularBookView(1L, "Dune", "Frank Herbert", 7, 2),
                new PopularBookView(2L, "Emma", "Jane Austen", 4, 0),
                new PopularBookView(3L, "Zorba", "N. Kazantzakis", 4, 0));
    }

    @Test
    void noLoansGivesAnEmptyReport() {
        when(loans.countLoansByBook(range.from(), range.until())).thenReturn(List.of());

        assertThat(processor.process(new PopularBooksCommand(range))).isEmpty();
    }
}
