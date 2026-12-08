package com.example.library;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    Optional<Loan> findByCopyIdAndReturnedAtIsNull(Long copyId);

    List<Loan> findByCopyIdOrderByCheckedOutAtDescIdDesc(Long copyId);

    List<Loan> findByMemberIdOrderByCheckedOutAtDescIdDesc(Long memberId);

    List<Loan> findByCheckedOutAtGreaterThanEqualAndCheckedOutAtLessThan(java.time.Instant from, java.time.Instant to);
}
