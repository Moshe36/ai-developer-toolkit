package com.example.library.reservation;

import com.example.library.reservation.Reservation;
import com.example.library.reservation.ReservationRepository;

import org.springframework.stereotype.Component;

@Component
public class RepositoryQueuePositionCalculator implements QueuePositionCalculator {

    private final ReservationRepository reservations;

    public RepositoryQueuePositionCalculator(ReservationRepository reservations) {
        this.reservations = reservations;
    }

    @Override
    public int positionOf(Reservation reservation) {
        return (int) reservations.countAhead(reservation.getBookId(), reservation.getId()) + 1;
    }
}