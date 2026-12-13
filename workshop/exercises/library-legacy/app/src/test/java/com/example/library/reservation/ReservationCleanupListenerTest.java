package com.example.library.reservation;

import com.example.library.event.BookRemovedEvent;
import com.example.library.event.MemberRemovedEvent;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.example.library.reservation.ReservationRepository;

import org.junit.jupiter.api.Test;

class ReservationCleanupListenerTest {

    private final ReservationRepository repository = mock(ReservationRepository.class);
    private final ReservationCleanupListener listener = new ReservationCleanupListener(repository);

    @Test
    void removedBookDeletesItsReservationsOnly() {
        listener.onBookRemoved(new BookRemovedEvent(3L));

        verify(repository).deleteByBookId(3L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void removedMemberDeletesTheirReservationsOnly() {
        listener.onMemberRemoved(new MemberRemovedEvent(4L));

        verify(repository).deleteByMemberId(4L);
        verifyNoMoreInteractions(repository);
    }
}