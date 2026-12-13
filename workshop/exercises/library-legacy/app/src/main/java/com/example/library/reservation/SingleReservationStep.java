package com.example.library.reservation;

import com.example.library.reservation.ReservationConstants;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;
import com.example.library.reservation.ReservationRepository;

/** A member can hold only one reservation per book. */
public class SingleReservationStep implements ReservationStep {

    private final ReservationRepository reservations;

    public SingleReservationStep(ReservationRepository reservations) {
        this.reservations = reservations;
    }

    public static StateConflictException alreadyReserved(Long bookId, Long memberId) {
        return new StateConflictException(ErrorCode.ALREADY_RESERVED,
                "Member " + memberId + " already has a reservation for book " + bookId + ".",
                ReservationConstants.FIELD_MEMBER_ID);
    }

    @Override
    public ReserveCommand apply(ReserveCommand command) {
        if (reservations.existsByBookIdAndMemberId(command.bookId(), command.memberId())) {
            throw alreadyReserved(command.bookId(), command.memberId());
        }
        return command;
    }
}