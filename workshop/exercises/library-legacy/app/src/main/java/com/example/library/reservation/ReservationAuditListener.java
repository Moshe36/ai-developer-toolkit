package com.example.library.reservation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class ReservationAuditListener {

    private static final Logger log = LoggerFactory.getLogger(ReservationAuditListener.class);

    @EventListener
    @Order(2)
    public void onReservationCreated(ReservationCreatedEvent event) {
        log.info("Reservation audit: reservationId={} bookId={} memberId={} created", event.reservationId(),
                event.bookId(), event.memberId());
    }

    @EventListener
    public void onReservationCancelled(ReservationCancelledEvent event) {
        log.info("Reservation audit: reservationId={} bookId={} memberId={} cancelled", event.reservationId(),
                event.bookId(), event.memberId());
    }
}