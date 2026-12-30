package com.example.library;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CopyRepository extends JpaRepository<Copy, Long> {

    List<Copy> findByBookIdOrderById(Long bookId);

    List<Copy> findByStatusAndDueAtBeforeOrderByDueAtAscIdAsc(CopyStatus status, java.time.Instant now);

    List<Copy> findByStatusOrderByHoldExpiresAtAscIdAsc(CopyStatus status);

    List<Copy> findByBookIdAndStatus(Long bookId, CopyStatus status);

    boolean existsByBookId(Long bookId);

    long countByBorrowerIdAndStatus(Long borrowerId, CopyStatus status);

    boolean existsByBorrowerIdAndStatusAndDueAtBefore(Long borrowerId, CopyStatus status, java.time.Instant now);

    long countByBorrowerIdAndStatusAndDueAtBefore(Long borrowerId, CopyStatus status, java.time.Instant now);

    List<Copy> findByConditionAndStatusNotOrderByIdAsc(CopyCondition condition, CopyStatus status);

    boolean existsByBookIdAndStatus(Long bookId, CopyStatus status);

    boolean existsByBorrowerIdAndStatus(Long borrowerId, CopyStatus status);
}

