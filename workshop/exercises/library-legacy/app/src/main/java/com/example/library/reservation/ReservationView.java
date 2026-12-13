package com.example.library.reservation;

import java.time.Instant;

/**
 * A reservation together with its current place in the book's queue (1 = next) and the informational hint
 * whether another edition of the book has an available copy.
 */
public record ReservationView(Long id, Long bookId, Long memberId, Instant createdAt, int position,
        boolean otherEditionAvailable) {

    public ReservationView(Long id, Long bookId, Long memberId, Instant createdAt, int position) {
        this(id, bookId, memberId, createdAt, position, false);
    }
}
