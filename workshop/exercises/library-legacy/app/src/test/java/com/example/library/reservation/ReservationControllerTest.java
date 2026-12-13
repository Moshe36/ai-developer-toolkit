package com.example.library.reservation;

import com.example.library.web.LibraryController;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import com.example.library.reservation.ReservationRequest;
import com.example.library.reservation.ReservationResponse;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.exception.StateConflictException;
import com.example.library.facade.LibraryFacade;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LibraryController.class)
class ReservationControllerTest {

    private static final Instant AT = Instant.parse("2026-12-03T08:51:55Z");

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LibraryFacade facade;

    @Test
    void reserveReturnsCreatedWithPosition() throws Exception {
        when(facade.reserve(3L, new ReservationRequest(7L))).thenReturn(new ReservationResponse(1L, 3L, 7L, AT, 1));

        mvc.perform(post("/books/3/reservations").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":7}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.bookId").value(3))
                .andExpect(jsonPath("$.memberId").value(7))
                .andExpect(jsonPath("$.createdAt").value("2026-12-03T08:51:55Z"))
                .andExpect(jsonPath("$.position").value(1));
    }

    @Test
    void missingMemberIdIsValidationError() throws Exception {
        mvc.perform(post("/books/3/reservations").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("memberId"));
    }

    @Test
    void missingBodyIsMalformedAndBadIdIsInvalidParameter() throws Exception {
        mvc.perform(post("/books/3/reservations").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        mvc.perform(get("/books/abc/reservations")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.field").value("bookId"));
    }

    @Test
    void conflictsUseTheErrorEnvelope() throws Exception {
        when(facade.reserve(3L, new ReservationRequest(7L))).thenThrow(new StateConflictException(
                ErrorCode.ALREADY_RESERVED, "Already.", "memberId"));

        mvc.perform(post("/books/3/reservations").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":7}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_RESERVED"))
                .andExpect(jsonPath("$.field").value("memberId"));
    }

    @Test
    void queueAndSingleReservationAreReturned() throws Exception {
        when(facade.listReservations(3L)).thenReturn(List.of(new ReservationResponse(1L, 3L, 7L, AT, 1)));
        when(facade.getReservation(3L, 7L)).thenReturn(new ReservationResponse(1L, 3L, 7L, AT, 1));

        mvc.perform(get("/books/3/reservations")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].position").value(1));
        mvc.perform(get("/books/3/reservations/7")).andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(7));
    }

    @Test
    void cancelReturnsNoContentAndUnknownReservationIsNotFound() throws Exception {
        mvc.perform(delete("/books/3/reservations/7")).andExpect(status().isNoContent());
        verify(facade).cancelReservation(3L, 7L);

        doThrow(new ResourceNotFoundException("Reservation", 8L)).when(facade).cancelReservation(3L, 8L);
        mvc.perform(delete("/books/3/reservations/8")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}