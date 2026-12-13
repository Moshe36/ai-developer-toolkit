package com.example.library.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import com.example.library.reservation.ReservationRequest;
import com.example.library.reservation.ReservationResponse;
import com.example.library.reservation.ReservationView;
import com.example.library.reservation.ReserveCommand;

import org.junit.jupiter.api.Test;

class ReservationMapperTest {

    private final ReservationMapper mapper = new ReservationMapper();

    @Test
    void requestBecomesCommandWithPathBookId() {
        assertThat(mapper.toCommand(4L, new ReservationRequest(9L))).isEqualTo(new ReserveCommand(4L, 9L));
    }

    @Test
    void viewBecomesResponse() {
        Instant at = Instant.parse("2026-12-03T08:51:55Z");

        ReservationResponse response = mapper.toResponse(new ReservationView(1L, 2L, 3L, at, 4));

        assertThat(response).isEqualTo(new ReservationResponse(1L, 2L, 3L, at, 4));
    }
}