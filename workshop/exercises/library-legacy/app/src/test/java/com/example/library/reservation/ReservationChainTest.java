package com.example.library.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.library.domain.CopyStatus;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.repository.CopyRepository;
import com.example.library.reservation.ReservationRepository;

import org.junit.jupiter.api.Test;

class ReservationChainTest {

    private final CopyRepository copies = mock(CopyRepository.class);
    private final ReservationRepository reservations = mock(ReservationRepository.class);
    private final ReservationChain chain = ReservationChainFactory.create(copies, reservations);

    @Test
    void passesWhenNoCopyIsAvailableAndMemberHasNoReservation() {
        ReserveCommand command = new ReserveCommand(1L, 2L);

        assertThat(chain.process(command)).isEqualTo(command);
    }

    @Test
    void availableCopyIsRejectedBeforeTheDuplicateCheck() {
        when(copies.existsByBookIdAndStatus(1L, CopyStatus.AVAILABLE)).thenReturn(true);

        assertThatThrownBy(() -> chain.process(new ReserveCommand(1L, 2L)))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_AVAILABLE);
                    assertThat(e.getField()).isNull();
                });
        verifyNoInteractions(reservations);
    }

    @Test
    void existingReservationIsRejectedOnTheMemberIdField() {
        when(reservations.existsByBookIdAndMemberId(1L, 2L)).thenReturn(true);

        assertThatThrownBy(() -> chain.process(new ReserveCommand(1L, 2L)))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.ALREADY_RESERVED);
                    assertThat(e.getField()).isEqualTo("memberId");
                });
        verify(copies).existsByBookIdAndStatus(1L, CopyStatus.AVAILABLE);
    }
}