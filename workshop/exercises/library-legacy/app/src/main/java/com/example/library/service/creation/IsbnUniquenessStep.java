package com.example.library.service.creation;

import com.example.library.constants.BookConstants;
import com.example.library.domain.Book;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;
import com.example.library.repository.BookRepository;

public class IsbnUniquenessStep implements BookCreationStep {

    private final BookRepository repository;

    public IsbnUniquenessStep(BookRepository repository) {
        this.repository = repository;
    }

    public static StateConflictException alreadyUsed() {
        return new StateConflictException(ErrorCode.ISBN_ALREADY_USED,
                "A book with this ISBN already exists.", BookConstants.FIELD_ISBN);
    }

    @Override
    public Book apply(Book book) {
        if (book.getIsbn() != null && repository.existsByIsbn(book.getIsbn())) {
            throw alreadyUsed();
        }
        return book;
    }
}
