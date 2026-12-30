package com.example.library.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.example.library.domain.Payment;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class PaymentRepositoryIntegrationTest {

    @Autowired
    PaymentRepository payments;

    @Autowired
    PaymentLedgerService ledger;

    private Payment save(long memberId, String amount, String paidAt) {
        Payment payment = new Payment();
        payment.setMemberId(memberId);
        payment.setAmount(new BigDecimal(amount));
        payment.setPaidAt(Instant.parse(paidAt));
        return payments.saveAndFlush(payment);
    }

    @Test
    void totalsOnlyTheMembersOwnPayments() {
        save(9001L, "0.75", "2026-12-03T08:00:00Z");
        save(9001L, "1.25", "2026-12-03T09:00:00Z");
        save(9002L, "5.00", "2026-12-03T09:00:00Z");

        assertThat(ledger.totalPaidBy(9001L)).isEqualTo(new BigDecimal("2.00"));
        assertThat(ledger.totalPaidBy(9003L)).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void listsNewestFirst() {
        Payment older = save(9011L, "1.00", "2026-12-03T08:00:00Z");
        Payment newer = save(9011L, "2.00", "2026-12-03T09:00:00Z");

        List<Payment> listed = ledger.paymentsOf(9011L);

        assertThat(listed).extracting(Payment::getId).containsExactly(newer.getId(), older.getId());
    }
}
