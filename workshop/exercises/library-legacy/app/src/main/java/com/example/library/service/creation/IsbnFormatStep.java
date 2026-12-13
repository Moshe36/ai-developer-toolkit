package com.example.library.service.creation;

import com.example.library.constants.BookConstants;
import com.example.library.domain.Book;
import com.example.library.exception.InvalidFieldException;
import com.example.library.isbn.IsbnUtils;

public class IsbnFormatStep implements BookCreationStep {

    @Override
    public Book apply(Book book) {
        String isbn = IsbnUtils.normalize(book.getIsbn());
        if (isbn != null && !IsbnUtils.isValid(isbn)) {
            throw new InvalidFieldException(BookConstants.FIELD_ISBN, BookConstants.ISBN_MESSAGE);
        }
        book.setIsbn(isbn);
        return book;
    }
}
