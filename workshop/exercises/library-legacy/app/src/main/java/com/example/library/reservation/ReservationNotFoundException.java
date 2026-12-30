package com.example.library.reservation;

import com.example.library.reservation.ReservationConstants;
import com.example.library.exception.ResourceNotFoundException;

public class ReservationNotFoundException extends ResourceNotFoundException {

    public ReservationNotFoundException(Long bookId, Long memberId) {
        super(ReservationConstants.ENTITY_NAME + " of member " + memberId + " for book " + bookId
                + " was not found.");
    }
}