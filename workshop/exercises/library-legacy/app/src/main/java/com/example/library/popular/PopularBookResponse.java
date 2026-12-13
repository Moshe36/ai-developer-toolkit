package com.example.library.popular;

public record PopularBookResponse(Long bookId, String title, String author, long loanCount,
        long reservationsWaiting) {
}
