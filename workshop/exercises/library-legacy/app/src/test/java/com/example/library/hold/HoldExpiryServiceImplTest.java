package com.example.library.hold;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import com.example.library.domain.Book;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.event.HoldExpiredEvent;
import com.example.library.repository.CopyRepository;
import com.example.library.reservation.ReservationRepository;
import com.example.library.service.CopyService;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class HoldExpiryServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-06T08:51:55Z");

    private final CopyRepository copyRepository = mock(CopyRepository.class);
    private final CopyService copyService = mock(CopyService.class);
    private final ReservationRepository reservations = mock(ReservationRepository.class);
    private final HoldService holds = mock(HoldService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final HoldExpiryServiceImpl service = new HoldExpiryServiceImpl(copyRepository, copyService,
            reservations, holds, events);

    private Copy heldCopy(Instant expiresAt) {
        Book book = new Book();
        book.setId(3L);
        Copy copy = new Copy();
        copy.setId(7L);
        copy.setBook(book);
        copy.setStatus(CopyStatus.HELD);
        copy.setHeldForMemberId(4L);
        copy.setHoldExpiresAt(expiresAt);
        return copy;
    }

    @Test
    void removesTheReservationReleasesTheCopyAndPublishes() {
        Copy copy = heldCopy(NOW);
        when(copyRepository.findIdsWithHoldExpiredBy(CopyStatus.HELD, NOW)).thenReturn(List.of(7L));
        when(copyService.getForUpdate(7L)).thenReturn(copy);

        assertThat(service.expireDueHolds(NOW)).isEqualTo(1);

        verify(reservations).deleteByBookIdAndMemberId(3L, 4L);
        verify(holds).release(copy, NOW);
        verify(copyService).save(copy);
        verify(events).publishEvent(new HoldExpiredEvent(7L, 3L, 4L, NOW));
    }

    @Test
    void skipsACopyThatChangedBeforeItsLockWasTaken() {
        Copy checkedOut = heldCopy(NOW);
        checkedOut.setStatus(CopyStatus.CHECKED_OUT);
        checkedOut.setHeldForMemberId(null);
        checkedOut.setHoldExpiresAt(null);
        Copy renewedHold = heldCopy(NOW.plusSeconds(1));
        renewedHold.setId(8L);
        when(copyRepository.findIdsWithHoldExpiredBy(CopyStatus.HELD, NOW)).thenReturn(List.of(7L, 8L));
        when(copyService.getForUpdate(7L)).thenReturn(checkedOut);
        when(copyService.getForUpdate(8L)).thenReturn(renewedHold);

        assertThat(service.expireDueHolds(NOW)).isZero();

        verify(reservations, never()).deleteByBookIdAndMemberId(any(), any());
        verify(holds, never()).release(any(), any());
        verify(events, never()).publishEvent(any(Object.class));
    }
}
