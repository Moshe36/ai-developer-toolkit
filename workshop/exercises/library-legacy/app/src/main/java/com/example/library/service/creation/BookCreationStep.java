package com.example.library.service.creation;

import com.example.library.domain.Book;

public interface BookCreationStep {

    Book apply(Book book);
}
