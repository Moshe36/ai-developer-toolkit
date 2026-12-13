package com.example.library.popular;

/** One row of the loan count query: a book and how many loans started in the range. */
public record PopularBookLoanCount(Long bookId, String title, String author, long loanCount) {
}
