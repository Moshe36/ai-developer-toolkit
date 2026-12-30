package com.example.library.reservation;

import com.example.library.domain.Book;

/** Tells whether another edition (same title and author, different book) of a book has an available copy. */
public interface EditionAvailabilityChecker {

    boolean otherEditionAvailable(Book book);
}
