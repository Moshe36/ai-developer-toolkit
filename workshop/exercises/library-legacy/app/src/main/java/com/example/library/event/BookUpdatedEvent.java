package com.example.library.event;

public record BookUpdatedEvent(Long bookId, String isbn, Integer publicationYear) {
}
