package com.example.library.event;

import com.example.library.reservation.ReservationRepository;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Checking out a held copy fulfils and closes the member's reservation. Runs inside the checkout transaction, so a
 * failure rolls the checkout back.
 */
@Component
public class HoldFulfilmentListener {

    private final ReservationRepository reservations;

    public HoldFulfilmentListener(ReservationRepository reservations) {
        this.reservations = reservations;
    }

    @EventListener
    @Order(10)
    public void onHoldFulfilled(HoldFulfilledEvent event) {
        reservations.deleteByBookIdAndMemberId(event.bookId(), event.memberId());
    }
}
