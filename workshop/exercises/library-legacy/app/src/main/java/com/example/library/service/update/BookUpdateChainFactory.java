package com.example.library.service.update;

import java.time.Clock;
import java.util.List;

import com.example.library.repository.BookRepository;
import com.example.library.service.creation.BookCreationChainFactory;

public final class BookUpdateChainFactory {

    private BookUpdateChainFactory() {
    }

    /** Steps run in order: field validation (year, ISBN format), then ISBN ownership. */
    public static BookUpdateChain create(BookRepository repository, Clock clock) {
        return new BookUpdateChain(List.of(
                new BookFieldValidationStep(BookCreationChainFactory.fieldSteps(clock)),
                new IsbnOwnershipStep(repository)));
    }
}
