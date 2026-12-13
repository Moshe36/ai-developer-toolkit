package com.example.library.popular;

import java.util.Comparator;

import org.springframework.stereotype.Component;

/** Most loans first, ties by title, then by id so the order is always the same. */
@Component
public class PopularBooksOrdering implements Comparator<PopularBookView> {

    private static final Comparator<PopularBookView> ORDER = Comparator
            .comparingLong(PopularBookView::loanCount).reversed()
            .thenComparing(PopularBookView::title)
            .thenComparing(PopularBookView::bookId);

    @Override
    public int compare(PopularBookView first, PopularBookView second) {
        return ORDER.compare(first, second);
    }
}
