package com.example.library.service.update;

import com.example.library.domain.Book;

public record BookUpdateCommand(Long bookId, Book changes) {
}
