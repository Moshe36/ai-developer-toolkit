package com.example.library.reservation;

public record ReservationCreatedEvent(Long reservationId, Long bookId, Long memberId) {
}