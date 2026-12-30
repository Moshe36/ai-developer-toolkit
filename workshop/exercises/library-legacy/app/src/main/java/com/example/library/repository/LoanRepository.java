package com.example.library.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.example.library.domain.Loan;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** The loan that is still running for the copy, if any; a copy has at most one. */
    Optional<Loan> findByCopyIdAndReturnedAtIsNull(Long copyId);

    List<Loan> findByCopyIdOrderByCheckedOutAtDescIdDesc(Long copyId);

    @Query("select l from Loan l where l.memberId = :memberId order by l.checkedOutAt desc, l.id desc")
    List<Loan> findHistoryByMemberId(@Param("memberId") Long memberId);

    /**
     * Sum of the recorded late fees and replacement fees of the member's loans; null when none has a fee. Payments are
     * taken off by the balance code.
     */
    @Query("select sum(coalesce(l.lateFee, 0) + coalesce(l.replacementFee, 0)) from Loan l "
            + "where l.memberId = :memberId and (l.lateFee is not null or l.replacementFee is not null)")
    BigDecimal sumChargesByMemberId(@Param("memberId") Long memberId);
}
