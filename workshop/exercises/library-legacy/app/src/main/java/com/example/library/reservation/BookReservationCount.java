package com.example.library.reservation;

/** How many reservations are in a book's queue. */
public record BookReservationCount(Long bookId, long size) {
}
