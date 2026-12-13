package com.example.library.popular;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.example.library.reservation.BookReservationCount;
import com.example.library.reservation.ReservationRepository;

import org.junit.jupiter.api.Test;

class PopularBooksProcessorTest {

    private final PopularBooksRepository loans = mock(PopularBooksRepository.class);
    private final ReservationRepository reservations = mock(ReservationRepository.class);
    private final PopularBooksProcessor processor = new PopularBooksProcessor(loans, reservations,
            new PopularBooksOrdering());
    private final PopularBooksRange range = PopularBooksRange.ofInclusiveDays(LocalDate.parse("2026-11-01"),
            LocalDate.parse("2026-11-30"));

    @Test
    void addsTheQueueSizeAndOrdersByLoansThenTitle() {
        Instant from = range.from();
        Instant until = range.until();
        when(loans.countLoansByBook(from, until)).thenReturn(List.of(
                new PopularBookLoanCount(3L, "Zorba", "N. Kazantzakis", 4),
                new PopularBookLoanCount(1L, "Dune", "Frank Herbert", 7),
                new PopularBookLoanCount(2L, "Emma", "Jane Austen", 4)));
        when(reservations.countQueues()).thenReturn(List.of(new BookReservationCount(1L, 2)));

        List<PopularBookView> rows = processor.process(new PopularBooksCommand(range));

        assertThat(rows).containsExactly(new PopularBookView(1L, "Dune", "Frank Herbert", 7, 2),
                new PopularBookView(2L, "Emma", "Jane Austen", 4, 0),
                new PopularBookView(3L, "Zorba", "N. Kazantzakis", 4, 0));
    }

    @Test
    void noLoansGivesAnEmptyReportWithoutReadingQueues() {
        when(loans.countLoansByBook(range.from(), range.until())).thenReturn(List.of());

        assertThat(processor.process(new PopularBooksCommand(range))).isEmpty();
        verifyNoInteractions(reservations);
    }
}
