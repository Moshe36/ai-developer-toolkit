package com.example.library.reservation;

import com.example.library.reservation.ReservationRequest;
import com.example.library.reservation.ReservationResponse;
import com.example.library.reservation.ReservationView;
import com.example.library.reservation.ReserveCommand;

import org.springframework.stereotype.Component;

@Component
public class ReservationMapper {

    public ReserveCommand toCommand(Long bookId, ReservationRequest request) {
        return new ReserveCommand(bookId, request.memberId(), request.editionBookId());
    }

    public ReservationResponse toResponse(ReservationView view) {
        return new ReservationResponse(view.id(), view.bookId(), view.memberId(), view.createdAt(),
                view.position(), view.otherEditionAvailable());
    }
}
