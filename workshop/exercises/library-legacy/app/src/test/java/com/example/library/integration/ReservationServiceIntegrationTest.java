package com.example.library.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import com.example.library.domain.Book;
import com.example.library.domain.Copy;
import com.example.library.domain.Member;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.lending.LendingService;
import com.example.library.reservation.ReservationRepository;
import com.example.library.reservation.ReservationService;
import com.example.library.reservation.ReservationView;
import com.example.library.service.BookService;
import com.example.library.service.CopyService;
import com.example.library.service.MemberService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(FixedClockConfig.class)
class ReservationServiceIntegrationTest {

    @Autowired
    ReservationService reservations;
    @Autowired
    ReservationRepository reservationRepository;
    @Autowired
    BookService books;
    @Autowired
    CopyService copies;
    @Autowired
    MemberService members;
    @Autowired
    LendingService lending;

    private static int counter;

    private Member member() {
        Member m = new Member();
        m.setName("Member");
        m.setEmail("reservation-" + (++counter) + "@example.com");
        return members.create(m);
    }

    private Book bookWithCheckedOutCopy(Member borrower) {
        Book b = new Book();
        b.setTitle("Dune");
        b.setAuthor("Frank Herbert");
        Book book = books.create(b);
        Copy copy = copies.addCopy(book.getId());
        lending.checkout(copy.getId(), borrower.getId());
        return book;
    }

    private LibraryException conflict(Runnable action) {
        return (LibraryException) catchThrowable(action);
    }

    private Throwable catchThrowable(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            return e;
        }
        throw new AssertionError("expected an exception");
    }

    @Test
    void queueIsFirstComeFirstServedAndClosesUpOnCancel() {
        Member borrower = member();
        Member first = member();
        Member second = member();
        Member third = member();
        Book book = bookWithCheckedOutCopy(borrower);

        assertThat(reservations.reserve(book.getId(), first.getId()).position()).isEqualTo(1);
        assertThat(reservations.reserve(book.getId(), second.getId()).position()).isEqualTo(2);
        assertThat(reservations.reserve(book.getId(), third.getId()).position()).isEqualTo(3);

        reservations.cancel(book.getId(), first.getId());

        List<ReservationView> queue = reservations.listForBook(book.getId());
        assertThat(queue).extracting(ReservationView::memberId).containsExactly(second.getId(), third.getId());
        assertThat(queue).extracting(ReservationView::position).containsExactly(1, 2);
        assertThat(reservations.getForMember(book.getId(), third.getId()).position()).isEqualTo(2);
        assertThatThrownBy(() -> reservations.getForMember(book.getId(), first.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void secondReservationBySameMemberIsRejected() {
        Member borrower = member();
        Member waiting = member();
        Book book = bookWithCheckedOutCopy(borrower);
        reservations.reserve(book.getId(), waiting.getId());

        LibraryException e = conflict(() -> reservations.reserve(book.getId(), waiting.getId()));

        assertThat(e.getCode()).isEqualTo(ErrorCode.ALREADY_RESERVED);
        assertThat(e.getField()).isEqualTo("memberId");
        assertThat(reservations.listForBook(book.getId())).hasSize(1);
    }

    @Test
    void reservingIsRefusedWhileACopyIsAvailable() {
        Member waiting = member();
        Member borrower = member();
        Book book = bookWithCheckedOutCopy(borrower);
        Copy spare = copies.addCopy(book.getId());

        LibraryException e = conflict(() -> reservations.reserve(book.getId(), waiting.getId()));
        assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_AVAILABLE);

        lending.checkout(spare.getId(), borrower.getId());
        assertThat(reservations.reserve(book.getId(), waiting.getId()).position()).isEqualTo(1);
    }

    @Test
    void unknownBookOrMemberIsNotFound() {
        Member borrower = member();
        Book book = bookWithCheckedOutCopy(borrower);

        assertThatThrownBy(() -> reservations.reserve(book.getId() + 1000, borrower.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> reservations.reserve(book.getId(), borrower.getId() + 1000))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> reservations.listForBook(book.getId() + 1000))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void removingAMemberRemovesTheirReservationsAndTheOthersMoveUp() {
        Member borrower = member();
        Member leaving = member();
        Member staying = member();
        Book book = bookWithCheckedOutCopy(borrower);
        reservations.reserve(book.getId(), leaving.getId());
        reservations.reserve(book.getId(), staying.getId());

        members.remove(leaving.getId());

        assertThat(reservationRepository.existsByBookIdAndMemberId(book.getId(), leaving.getId())).isFalse();
        assertThat(reservations.getForMember(book.getId(), staying.getId()).position()).isEqualTo(1);
    }

    @Test
    void removingABookRemovesItsReservations() {
        Member waiting = member();
        Book b = new Book();
        b.setTitle("Copyless");
        b.setAuthor("Someone");
        Long bookId = books.create(b).getId();
        reservations.reserve(bookId, waiting.getId());
        assertThat(reservationRepository.findByBookIdOrderByIdAsc(bookId)).hasSize(1);

        books.remove(bookId);

        assertThat(reservationRepository.findByBookIdOrderByIdAsc(bookId)).isEmpty();
        assertThat(reservationRepository.existsByBookIdAndMemberId(bookId, waiting.getId())).isFalse();
    }
}
