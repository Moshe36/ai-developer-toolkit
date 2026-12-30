package com.example.library.event;

public record BookCreatedEvent(Long bookId, String isbn, Integer publicationYear) {
}
