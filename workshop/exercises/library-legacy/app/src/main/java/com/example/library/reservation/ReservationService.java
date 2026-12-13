package com.example.library.reservation;

import java.util.List;

import com.example.library.reservation.Reservation;
import com.example.library.service.EntityService;

public interface ReservationService extends EntityService<Reservation, Long> {

    ReservationView reserve(Long bookId, Long memberId);

    /** As above; {@code editionBookId} optionally names a different edition (same title and author) of the book. */
    ReservationView reserve(Long bookId, Long memberId, Long editionBookId);

    /** The queue of the book in order. Unknown books give 404. */
    List<ReservationView> listForBook(Long bookId);

    /** The member's reservation with its current position. Unknown book, member or reservation gives 404. */
    ReservationView getForMember(Long bookId, Long memberId);

    /** Cancels the member's reservation; the members behind move up. Unknown book, member or reservation gives 404. */
    void cancel(Long bookId, Long memberId);
}
