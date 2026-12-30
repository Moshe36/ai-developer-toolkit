package com.example.library.reservation;

import com.example.library.reservation.ReservationConstants;

import jakarta.validation.constraints.NotNull;

public record ReservationRequest(@NotNull(message = ReservationConstants.MEMBER_ID_MESSAGE) Long memberId,
        Long editionBookId) {

    public ReservationRequest(Long memberId) {
        this(memberId, null);
    }
}
