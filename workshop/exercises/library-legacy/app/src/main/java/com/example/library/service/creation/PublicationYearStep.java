package com.example.library.service.creation;

import com.example.library.constants.BookConstants;
import com.example.library.domain.Book;
import com.example.library.exception.InvalidFieldException;
import com.example.library.validation.PublicationYearPolicy;

public class PublicationYearStep implements BookCreationStep {

    private final PublicationYearPolicy policy;

    public PublicationYearStep(PublicationYearPolicy policy) {
        this.policy = policy;
    }

    @Override
    public Book apply(Book book) {
        if (!policy.accepts(book.getPublicationYear())) {
            throw new InvalidFieldException(BookConstants.FIELD_PUBLICATION_YEAR,
                    BookConstants.PUBLICATION_YEAR_MESSAGE);
        }
        return book;
    }
}
