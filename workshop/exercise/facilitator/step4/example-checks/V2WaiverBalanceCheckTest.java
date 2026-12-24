package com.example.library.fees.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import com.example.library.lending.model.Loan;
import com.example.library.lending.repository.LoanRepository;
import org.junit.jupiter.api.Test;

class V2WaiverBalanceCheckTest {
    @Test
    void v2SubtractsPaymentsAndWaivers() {
        LoanRepository loans = mock(LoanRepository.class);
        PaymentLedgerService payments = mock(PaymentLedgerService.class);
        WaiverLedgerService waivers = mock(WaiverLedgerService.class);
        Loan loan = new Loan();
        loan.setLateFee(new BigDecimal("10.00"));
        when(loans.findHistoryByMemberId(7L)).thenReturn(List.of(loan));
        when(payments.totalPaidBy(7L)).thenReturn(new BigDecimal("1.00"));
        when(waivers.totalWaivedFor(7L)).thenReturn(new BigDecimal("3.00"));
        MemberBalanceServiceV2 service = new MemberBalanceServiceV2(loans, payments, waivers,
                new UnpaidFeesBalanceCalculator());

        assertThat(service.balanceOf(7L)).isEqualByComparingTo("6.00");
    }
}
