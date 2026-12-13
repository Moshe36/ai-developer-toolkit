package com.example.library.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyCondition;
import com.example.library.domain.CopyStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CopyRepository extends JpaRepository<Copy, Long> {

    /** Copies in {@code status} of books other than {@code bookId} with the same title and author. */
    @Query("select count(c) from Copy c where c.book.id <> :bookId and c.book.title = :title "
            + "and c.book.author = :author and c.status = :status")
    long countOtherEditionCopies(@Param("bookId") Long bookId, @Param("title") String title,
            @Param("author") String author, @Param("status") CopyStatus status);

    List<Copy> findByBookIdOrderByIdAsc(Long bookId);

    List<Copy> findByBookIdAndStatusNotOrderByIdAsc(Long bookId, CopyStatus status);

    boolean existsByBookId(Long bookId);

    boolean existsByBookIdAndStatus(Long bookId, CopyStatus status);

    boolean existsByMemberIdAndStatus(Long memberId, CopyStatus status);

    long countByMemberIdAndStatus(Long memberId, CopyStatus status);

    boolean existsByMemberIdAndStatusAndDueAtBefore(Long memberId, CopyStatus status, Instant now);

    /** How many copies the member holds that are in {@code status} with a due date strictly before {@code now}. */
    @Query("select count(c) from Copy c where c.member.id = :memberId and c.status = :status and c.dueAt < :now")
    long countOverdueByMember(@Param("memberId") Long memberId, @Param("status") CopyStatus status,
            @Param("now") Instant now);

    /** Copies in {@code condition} that are not in {@code status}, with their book, by copy id. */
    @Query("select c from Copy c join fetch c.book where c.condition = :condition and c.status <> :status "
            + "order by c.id asc")
    List<Copy> findWithConditionExceptStatus(@Param("condition") CopyCondition condition,
            @Param("status") CopyStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Copy c where c.id = :id")
    Optional<Copy> findByIdForUpdate(@Param("id") Long id);

    /** The members the book's copies in {@code status} are held for. */
    @Query("select c.heldForMemberId from Copy c where c.book.id = :bookId and c.status = :status "
            + "and c.heldForMemberId is not null")
    List<Long> findHeldForMemberIds(@Param("bookId") Long bookId, @Param("status") CopyStatus status);

    /** Ids only, so that a copy is re-read under its lock before it is changed. */
    @Query("select c.id from Copy c where c.book.id = :bookId and c.heldForMemberId = :memberId "
            + "and c.status = :status order by c.id asc")
    List<Long> findIdsHeldForMemberOfBook(@Param("bookId") Long bookId, @Param("memberId") Long memberId,
            @Param("status") CopyStatus status);

    /** Copies in {@code status} whose hold ends at or before {@code now}, longest expired first. */
    @Query("select c.id from Copy c where c.status = :status and c.holdExpiresAt <= :now "
            + "order by c.holdExpiresAt asc, c.id asc")
    List<Long> findIdsWithHoldExpiredBy(@Param("status") CopyStatus status, @Param("now") Instant now);

    @Query("select c.id from Copy c where c.heldForMemberId = :memberId and c.status = :status order by c.id asc")
    List<Long> findIdsHeldForMember(@Param("memberId") Long memberId, @Param("status") CopyStatus status);

    /** Copies in {@code status} whose due date is strictly before {@code now}, most overdue first. */
    @Query("select c from Copy c join fetch c.book join fetch c.member "
            + "where c.status = :status and c.dueAt < :now order by c.dueAt asc, c.id asc")
    List<Copy> findOverdue(@Param("status") CopyStatus status, @Param("now") Instant now);

    /** Copies in {@code status} that are held for a member, soonest hold expiry first. */
    @Query("select c from Copy c join fetch c.book where c.status = :status and c.heldForMemberId is not null "
            + "order by c.holdExpiresAt asc, c.id asc")
    List<Copy> findHeld(@Param("status") CopyStatus status);
}
