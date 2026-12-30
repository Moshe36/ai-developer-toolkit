package com.example.library.reservation;

import java.util.List;
import java.util.Optional;

import com.example.library.reservation.Reservation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    boolean existsByBookIdAndMemberId(Long bookId, Long memberId);

    Optional<Reservation> findByBookIdAndMemberId(Long bookId, Long memberId);

    List<Reservation> findByBookIdOrderByIdAsc(Long bookId);

    /** How many reservations for the book were made before the one with {@code id}. */
    @Query("select count(r) from Reservation r where r.bookId = :bookId and r.id < :id")
    long countAhead(@Param("bookId") Long bookId, @Param("id") Long id);

    /** The queue size of one book, counting reservations whose copy is held but not yet picked up. */
    long countByBookId(Long bookId);

    /** The queue size of every book that has a queue; a held copy keeps its reservation until pickup. */
    @Query("select new com.example.library.reservation.BookReservationCount(r.bookId, count(r)) "
            + "from Reservation r group by r.bookId")
    List<BookReservationCount> countQueues();

    long countByBookIdAndMemberId(Long bookId, Long memberId);

    /** How many reservations the member has over all books; a held copy keeps its reservation until pickup. */
    long countByMemberId(Long memberId);

    long deleteByBookId(Long bookId);

    long deleteByBookIdAndMemberId(Long bookId, Long memberId);

    long deleteByMemberId(Long memberId);
}