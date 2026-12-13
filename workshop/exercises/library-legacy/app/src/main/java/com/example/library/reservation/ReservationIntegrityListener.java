package com.example.library.reservation;

import com.example.library.reservation.ReservationRepository;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Runs first ({@code @Order(1)}) after a reservation is created and re-counts the member's reservations for the
 * book: there must be exactly one. A violation aborts the surrounding transaction.
 */
@Component
public class ReservationIntegrityListener {

    private final ReservationRepository reservations;

    public ReservationIntegrityListener(ReservationRepository reservations) {
        this.reservations = reservations;
    }

    @EventListener
    @Order(1)
    public void onReservationCreated(ReservationCreatedEvent event) {
        long count = reservations.countByBookIdAndMemberId(event.bookId(), event.memberId());
        if (count != 1) {
            throw new IllegalStateException("Member " + event.memberId() + " has " + count
                    + " reservations for book " + event.bookId() + " after reserving, expected exactly 1.");
        }
    }
}