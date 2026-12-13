package com.example.library.reservation;

import java.util.Objects;

import com.example.library.domain.Book;
import com.example.library.exception.InvalidFieldException;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.repository.BookRepository;

/** A named edition must be an existing book with the same title and author as the requested one. */
public class EditionMatchStep implements ReservationStep {

    private final BookRepository books;

    public EditionMatchStep(BookRepository books) {
        this.books = books;
    }

    @Override
    public ReserveCommand apply(ReserveCommand command) {
        if (command.editionBookId() == null) {
            return command;
        }
        Book edition = books.findById(command.editionBookId())
                .orElseThrow(() -> new ResourceNotFoundException("Book", command.editionBookId()));
        Book requested = books.findById(command.bookId())
                .orElseThrow(() -> new ResourceNotFoundException("Book", command.bookId()));
        if (!Objects.equals(edition.getTitle(), requested.getTitle())
                || !Objects.equals(edition.getAuthor(), requested.getAuthor())) {
            throw new InvalidFieldException(ReservationConstants.FIELD_EDITION_BOOK_ID,
                    ReservationConstants.EDITION_MISMATCH_MESSAGE);
        }
        return command;
    }
}
