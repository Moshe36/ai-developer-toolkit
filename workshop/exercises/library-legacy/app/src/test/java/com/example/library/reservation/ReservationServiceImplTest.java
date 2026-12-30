package com.example.library.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import com.example.library.reservation.Reservation;
import com.example.library.reservation.ReservationCancelledEvent;
import com.example.library.reservation.ReservationCreatedEvent;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.domain.Book;
import com.example.library.repository.BookRepository;
import com.example.library.repository.CopyRepository;
import com.example.library.reservation.ReservationRepository;
import com.example.library.service.BookService;
import com.example.library.service.MemberService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;

class ReservationServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-03T08:51:55.789Z");

    private final ReservationRepository repository = mock(ReservationRepository.class);
    private final CopyRepository copies = mock(CopyRepository.class);
    private final BookRepository bookRepository = mock(BookRepository.class);
    private final BookService books = mock(BookService.class);
    private final MemberService members = mock(MemberService.class);
    private final QueuePositionCalculator positions = new RepositoryQueuePositionCalculator(repository);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final ReservationServiceImpl service = new ReservationServiceImpl(repository, copies, books, members,
            positions, new ReservationViewMapper(), events, Clock.fixed(NOW, ZoneOffset.UTC), bookRepository,
            new RepositoryEditionAvailabilityChecker(copies));

    @BeforeEach
    void stubBooks() {
        Book book = new Book();
        book.setId(1L);
        book.setTitle("Dune");
        book.setAuthor("Frank Herbert");
        when(books.getForShare(1L)).thenReturn(book);
        when(books.getRequired(1L)).thenReturn(book);
        when(members.getForShare(any())).thenReturn(new com.example.library.domain.Member());
    }

    private Reservation stored(long id, long bookId, long memberId) {
        Reservation reservation = new Reservation();
        reservation.setId(id);
        reservation.setBookId(bookId);
        reservation.setMemberId(memberId);
        reservation.setCreatedAt(NOW);
        return reservation;
    }

    @Test
    void reserveSavesWithTruncatedClockTimeAndReportsPosition() {
        when(repository.saveAndFlush(any(Reservation.class))).thenAnswer(i -> {
            Reservation r = i.getArgument(0);
            r.setId(9L);
            return r;
        });
        when(repository.countAhead(1L, 9L)).thenReturn(2L);

        ReservationView view = service.reserve(1L, 2L);

        assertThat(view.id()).isEqualTo(9L);
        assertThat(view.position()).isEqualTo(3);
        assertThat(view.createdAt()).isEqualTo(Instant.parse("2026-12-03T08:51:55Z"));
        verify(events).publishEvent(new ReservationCreatedEvent(9L, 1L, 2L));
    }

    @Test
    void reserveWithoutMemberIdIsAValidationError() {
        assertThatThrownBy(() -> service.reserve(1L, null))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.VALIDATION_FAILED);
                    assertThat(e.getField()).isEqualTo("memberId");
                });
    }

    @Test
    void concurrentDuplicateBecomesAlreadyReserved() {
        when(repository.saveAndFlush(any(Reservation.class))).thenThrow(new DataIntegrityViolationException("dup"));

        assertThatThrownBy(() -> service.reserve(1L, 2L))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.ALREADY_RESERVED));
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void listNumbersTheQueueInOrder() {
        when(repository.findByBookIdOrderByIdAsc(1L)).thenReturn(List.of(stored(4, 1, 7), stored(6, 1, 8)));

        List<ReservationView> queue = service.listForBook(1L);

        assertThat(queue).extracting(ReservationView::memberId).containsExactly(7L, 8L);
        assertThat(queue).extracting(ReservationView::position).containsExactly(1, 2);
    }

    @Test
    void unknownReservationIsNotFound() {
        when(repository.findByBookIdAndMemberId(1L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getForMember(1L, 2L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.cancel(1L, 2L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void cancelDeletesAndPublishes() {
        Reservation reservation = stored(5, 1, 2);
        when(repository.findByBookIdAndMemberId(1L, 2L)).thenReturn(Optional.of(reservation));

        service.cancel(1L, 2L);

        verify(repository).delete(reservation);
        verify(events).publishEvent(new ReservationCancelledEvent(5L, 1L, 2L));
    }

    @Test
    void reserveReportsWhenAnotherEditionIsAvailable() {
        Book book = new Book();
        book.setId(1L);
        book.setTitle("Dune");
        book.setAuthor("Frank Herbert");
        when(books.getForShare(1L)).thenReturn(book);
        when(copies.countOtherEditionCopies(1L, "Dune", "Frank Herbert",
                com.example.library.domain.CopyStatus.AVAILABLE)).thenReturn(1L);
        when(repository.saveAndFlush(any(Reservation.class))).thenAnswer(i -> {
            Reservation r = i.getArgument(0);
            r.setId(9L);
            return r;
        });

        assertThat(service.reserve(1L, 2L).otherEditionAvailable()).isTrue();
    }

    @Test
    void reserveRefusesAnExpiredMembership() {
        com.example.library.domain.Member expired = new com.example.library.domain.Member();
        expired.setId(2L);
        expired.setExpiresAt(NOW);
        when(members.getForShare(2L)).thenReturn(expired);

        assertThatThrownBy(() -> service.reserve(1L, 2L)).isInstanceOfSatisfying(LibraryException.class, e -> {
            assertThat(e.getCode()).isEqualTo(ErrorCode.MEMBERSHIP_EXPIRED);
            assertThat(e.getField()).isEqualTo("memberId");
        });
        verify(repository, never()).saveAndFlush(any());
    }}
