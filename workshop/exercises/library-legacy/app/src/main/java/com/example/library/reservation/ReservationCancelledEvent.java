package com.example.library.reservation;

public record ReservationCancelledEvent(Long reservationId, Long bookId, Long memberId) {
}