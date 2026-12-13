package com.example.library.reservation;

import com.example.library.reservation.Reservation;

import org.springframework.stereotype.Component;

@Component
public class ReservationViewMapper {

    public ReservationView toView(Reservation reservation, int position) {
        return toView(reservation, position, false);
    }

    public ReservationView toView(Reservation reservation, int position, boolean otherEditionAvailable) {
        return new ReservationView(reservation.getId(), reservation.getBookId(), reservation.getMemberId(),
                reservation.getCreatedAt(), position, otherEditionAvailable);
    }
}
