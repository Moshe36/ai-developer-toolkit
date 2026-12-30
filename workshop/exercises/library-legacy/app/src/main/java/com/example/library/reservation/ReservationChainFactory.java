package com.example.library.reservation;

import java.util.List;

import com.example.library.repository.BookRepository;
import com.example.library.repository.CopyRepository;
import com.example.library.reservation.ReservationRepository;

public final class ReservationChainFactory {

    private ReservationChainFactory() {
    }

    /** Steps run in order: no copy available, then no existing reservation by the member. */
    public static ReservationChain create(CopyRepository copies, ReservationRepository reservations) {
        return new ReservationChain(List.of(
                new CopyUnavailableStep(copies),
                new SingleReservationStep(reservations)));
    }

    /** Like {@link #create(CopyRepository, ReservationRepository)}, with the edition check first. */
    public static ReservationChain create(CopyRepository copies, ReservationRepository reservations,
            BookRepository books) {
        return new ReservationChain(List.of(
                new EditionMatchStep(books),
                new CopyUnavailableStep(copies),
                new SingleReservationStep(reservations)));
    }
}
