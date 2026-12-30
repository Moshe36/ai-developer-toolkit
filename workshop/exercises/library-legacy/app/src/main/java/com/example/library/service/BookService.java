package com.example.library.service;

import java.util.List;

import com.example.library.domain.Book;
import com.example.library.search.BookSearchCriteria;

public interface BookService extends EntityService<Book, Long> {

    Book create(Book book);

    Book update(Long bookId, Book changes);

    void remove(Long bookId);

    Book getForShare(Long bookId);

    Book getForUpdate(Long bookId);

    List<Book> search(BookSearchCriteria criteria);
}
