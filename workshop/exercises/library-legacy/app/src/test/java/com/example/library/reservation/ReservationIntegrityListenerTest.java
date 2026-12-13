package com.example.library.reservation;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.library.reservation.ReservationRepository;

import org.junit.jupiter.api.Test;

class ReservationIntegrityListenerTest {

    private final ReservationRepository repository = mock(ReservationRepository.class);
    private final ReservationIntegrityListener listener = new ReservationIntegrityListener(repository);

    @Test
    void exactlyOneReservationPasses() {
        when(repository.countByBookIdAndMemberId(1L, 2L)).thenReturn(1L);

        assertThatCode(() -> listener.onReservationCreated(new ReservationCreatedEvent(5L, 1L, 2L)))
                .doesNotThrowAnyException();
    }

    @Test
    void anyOtherCountAbortsTheTransaction() {
        when(repository.countByBookIdAndMemberId(1L, 2L)).thenReturn(2L);

        assertThatThrownBy(() -> listener.onReservationCreated(new ReservationCreatedEvent(5L, 1L, 2L)))
                .isInstanceOf(IllegalStateException.class);
    }
}