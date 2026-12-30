package com.example.library.service.update;

import com.example.library.repository.BookRepository;
import com.example.library.service.creation.IsbnUniquenessStep;

/** An ISBN may be kept by its own book but not taken from another one. */
public class IsbnOwnershipStep implements BookUpdateStep {

    private final BookRepository repository;

    public IsbnOwnershipStep(BookRepository repository) {
        this.repository = repository;
    }

    @Override
    public BookUpdateCommand apply(BookUpdateCommand command) {
        String isbn = command.changes().getIsbn();
        if (isbn != null && repository.existsByIsbnAndIdNot(isbn, command.bookId())) {
            throw IsbnUniquenessStep.alreadyUsed();
        }
        return command;
    }
}
