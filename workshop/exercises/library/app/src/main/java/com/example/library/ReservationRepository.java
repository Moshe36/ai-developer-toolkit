package com.example.library;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByBookIdOrderByIdAsc(Long bookId);

    List<Reservation> findByBookIdAndCopyIdIsNullOrderByIdAsc(Long bookId);

    List<Reservation> findByMemberId(Long memberId);

    Optional<Reservation> findByCopyId(Long copyId);

    Optional<Reservation> findByBookIdAndMemberId(Long bookId, Long memberId);

    long countByBookId(Long bookId);

    long countByBookIdAndIdLessThan(Long bookId, Long id);

    void deleteByMemberId(Long memberId);

    void deleteByBookId(Long bookId);
}
