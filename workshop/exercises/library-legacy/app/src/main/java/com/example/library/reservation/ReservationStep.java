package com.example.library.reservation;

public interface ReservationStep {

    ReserveCommand apply(ReserveCommand command);
}