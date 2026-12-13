package com.example.library.payment;

import java.math.BigDecimal;
import java.util.List;

import com.example.library.domain.Payment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByMemberIdOrderByPaidAtDescIdDesc(Long memberId);

    /** Sum of everything the member has paid; null when there is no payment. */
    @Query("select sum(p.amount) from Payment p where p.memberId = :memberId")
    BigDecimal sumAmountByMemberId(@Param("memberId") Long memberId);
}
