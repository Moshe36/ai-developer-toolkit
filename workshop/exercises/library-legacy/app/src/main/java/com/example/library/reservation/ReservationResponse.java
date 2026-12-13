package com.example.library.reservation;

import java.time.Instant;

public record ReservationResponse(Long id, Long bookId, Long memberId, Instant createdAt, int position,
        boolean otherEditionAvailable) {

    public ReservationResponse(Long id, Long bookId, Long memberId, Instant createdAt, int position) {
        this(id, bookId, memberId, createdAt, position, false);
    }
}
