package com.example.library.popular;

import java.util.ArrayList;
import java.util.List;

import com.example.library.lending.Processor;
import com.example.library.reservation.ReservationRepository;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * V2 path, selected with {@code library.popular.v2-enabled=true}: asks for the queue size of each reported book on its
 * own and builds the rows with {@link PopularBookViewBuilder}. Gives the same report as {@link PopularBooksProcessor}.
 */
@Component
@ConditionalOnProperty(name = PopularBooksConstants.V2_ENABLED_PROPERTY, havingValue = "true")
public class PopularBooksProcessorV2 implements Processor<PopularBooksCommand, List<PopularBookView>> {

    private final PopularBooksRepository loans;
    private final ReservationRepository reservations;
    private final PopularBooksOrdering ordering;

    public PopularBooksProcessorV2(PopularBooksRepository loans, ReservationRepository reservations,
            PopularBooksOrdering ordering) {
        this.loans = loans;
        this.reservations = reservations;
        this.ordering = ordering;
    }

    @Override
    public List<PopularBookView> process(PopularBooksCommand command) {
        List<PopularBookView> rows = new ArrayList<>();
        for (PopularBookLoanCount count : loans.countLoansByBook(command.range().from(), command.range().until())) {
            rows.add(PopularBookViewBuilder.from(count)
                    .reservationsWaiting(reservations.countByBookId(count.bookId())).build());
        }
        rows.sort(ordering);
        return List.copyOf(rows);
    }
}
