package com.example.library.reservation;

import com.example.library.reservation.Reservation;

public interface QueuePositionCalculator {

    /** The place of the reservation in its book's queue, 1 for the next member to be served. */
    int positionOf(Reservation reservation);
}