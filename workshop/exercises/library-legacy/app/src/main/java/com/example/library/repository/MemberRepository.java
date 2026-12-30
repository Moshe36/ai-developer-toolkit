package com.example.library.repository;

import java.util.Optional;

import com.example.library.domain.Member;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<Member, Long> {

    boolean existsByEmailKey(String emailKey);

    boolean existsByEmailKeyAndIdNot(String emailKey, Long id);

    /** Removal takes this lock so that no checkout can attach a copy while the member is being deleted. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.id = :id")
    Optional<Member> findByIdForUpdate(@Param("id") Long id);

    /** Checkout takes this lock so that the member cannot be deleted before the checked-out copy is saved. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select m from Member m where m.id = :id")
    Optional<Member> findByIdForShare(@Param("id") Long id);
}
