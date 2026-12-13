package com.example.library.popular;

import java.time.LocalDate;

import org.springframework.stereotype.Component;

@Component
public class PopularBooksMapper {

    public PopularBooksQuery toQuery(LocalDate start, LocalDate end) {
        return new PopularBooksQuery(start, end);
    }

    public PopularBookResponse toResponse(PopularBookView view) {
        return new PopularBookResponse(view.bookId(), view.title(), view.author(), view.loanCount(),
                view.reservationsWaiting());
    }
}
