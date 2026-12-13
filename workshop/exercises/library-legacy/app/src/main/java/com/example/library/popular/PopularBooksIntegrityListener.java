package com.example.library.popular;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Aborts the request if the range is reversed, a row has no loans or a negative queue, or the rows are not in report order. */
@Component
public class PopularBooksIntegrityListener {

    private final PopularBooksOrdering ordering;

    public PopularBooksIntegrityListener(PopularBooksOrdering ordering) {
        this.ordering = ordering;
    }

    @EventListener
    @Order(1)
    public void onReported(PopularBooksReportedEvent event) {
        if (event.range().start().isAfter(event.range().end())) {
            throw new IllegalStateException("Popular books range starts after it ends: " + event.range().start() + " > "
                    + event.range().end());
        }
        List<PopularBookView> rows = event.rows();
        for (int i = 0; i < rows.size(); i++) {
            PopularBookView row = rows.get(i);
            if (row.loanCount() <= 0 || row.reservationsWaiting() < 0) {
                throw new IllegalStateException("Inconsistent popular books row for book " + row.bookId()
                        + ": loans=" + row.loanCount() + " waiting=" + row.reservationsWaiting());
            }
            if (i > 0 && ordering.compare(rows.get(i - 1), row) > 0) {
                throw new IllegalStateException("Popular books are not in report order at book " + row.bookId());
            }
        }
    }
}
