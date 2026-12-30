package com.example.library.popular;

import java.time.LocalDate;

/** The report request as given by the caller; both dates are optional. */
public record PopularBooksQuery(LocalDate start, LocalDate end) {
}
