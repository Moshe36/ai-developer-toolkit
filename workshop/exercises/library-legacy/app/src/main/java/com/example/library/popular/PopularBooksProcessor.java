package com.example.library.popular;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.example.library.lending.Processor;
import com.example.library.reservation.BookReservationCount;
import com.example.library.reservation.ReservationRepository;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Legacy path (default): reads the queue size of every book that has a queue in one query. {@link PopularBooksProcessorV2}
 * gives the same report.
 */
@Component
@ConditionalOnProperty(name = PopularBooksConstants.V2_ENABLED_PROPERTY, havingValue = "false", matchIfMissing = true)
public class PopularBooksProcessor implements Processor<PopularBooksCommand, List<PopularBookView>> {

    private final PopularBooksRepository loans;
    private final ReservationRepository reservations;
    private final PopularBooksOrdering ordering;

    public PopularBooksProcessor(PopularBooksRepository loans, ReservationRepository reservations,
            PopularBooksOrdering ordering) {
        this.loans = loans;
        this.reservations = reservations;
        this.ordering = ordering;
    }

    @Override
    public List<PopularBookView> process(PopularBooksCommand command) {
        List<PopularBookLoanCount> counts = loans.countLoansByBook(command.range().from(), command.range().until());
        if (counts.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> waiting = new HashMap<>();
        for (BookReservationCount queue : reservations.countQueues()) {
            waiting.put(queue.bookId(), queue.size());
        }
        return counts.stream()
                .map(row -> new PopularBookView(row.bookId(), row.title(), row.author(), row.loanCount(),
                        waiting.getOrDefault(row.bookId(), 0L)))
                .sorted(ordering)
                .toList();
    }
}
