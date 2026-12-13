package com.example.library.service.removal;

import com.example.library.domain.Book;

public interface BookRemovalRule {

    void verify(Book book);
}
