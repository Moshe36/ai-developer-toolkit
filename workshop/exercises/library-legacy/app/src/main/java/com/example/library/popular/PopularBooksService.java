package com.example.library.popular;

import java.util.List;

import com.example.library.domain.Book;
import com.example.library.service.EntityService;

public interface PopularBooksService extends EntityService<Book, Long> {

    /** Books ordered by the loans started in the query's range (default: the last 30 days), see the ticket rules. */
    List<PopularBookView> report(PopularBooksQuery query);
}
