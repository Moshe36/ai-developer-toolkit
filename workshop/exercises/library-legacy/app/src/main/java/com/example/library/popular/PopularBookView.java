package com.example.library.popular;

public record PopularBookView(Long bookId, String title, String author, long loanCount, long reservationsWaiting) {
}
