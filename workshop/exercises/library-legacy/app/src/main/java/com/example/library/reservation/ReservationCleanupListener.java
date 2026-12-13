package com.example.library.reservation;

import com.example.library.event.BookRemovedEvent;
import com.example.library.event.MemberRemovedEvent;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Removing a book or a member also removes their reservations. Runs after the audit listeners
 * ({@code @Order(10)}) inside the removal transaction, so a failure rolls the removal back.
 */
@Component
public class ReservationCleanupListener {

    private final ReservationRepository reservations;

    public ReservationCleanupListener(ReservationRepository reservations) {
        this.reservations = reservations;
    }

    @EventListener
    @Order(10)
    public void onBookRemoved(BookRemovedEvent event) {
        reservations.deleteByBookId(event.bookId());
    }

    @EventListener
    @Order(10)
    public void onMemberRemoved(MemberRemovedEvent event) {
        reservations.deleteByMemberId(event.memberId());
    }
}