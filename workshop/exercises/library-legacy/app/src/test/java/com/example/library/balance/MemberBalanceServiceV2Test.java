package com.example.library.balance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import com.example.library.domain.Loan;
import com.example.library.payment.PaymentLedgerService;
import com.example.library.repository.LoanRepository;

import org.junit.jupiter.api.Test;

class MemberBalanceServiceV2Test {

    private final LoanRepository loans = mock(LoanRepository.class);
    private final PaymentLedgerService ledger = mock(PaymentLedgerService.class);
    private final MemberBalanceServiceV2 service = new MemberBalanceServiceV2(loans, ledger, new UnpaidFeesBalanceCalculator());

    private Loan loan(String fee) {
        Loan loan = new Loan();
        loan.setLateFee(fee == null ? null : new BigDecimal(fee));
        return loan;
    }

    @Test
    void noLoansGiveZeroWithTwoDecimals() {
        when(ledger.totalPaidBy(1L)).thenReturn(new BigDecimal("0.00"));
        when(loans.findHistoryByMemberId(1L)).thenReturn(List.of());

        assertThat(service.balanceOf(1L)).isEqualTo(new BigDecimal("0.00"));
        assertThat(service.balanceOf(1L).scale()).isEqualTo(2);
    }

    @Test
    void sumsRecordedFeesAndSkipsLoansOnLoan() {
        when(ledger.totalPaidBy(1L)).thenReturn(new BigDecimal("0.00"));
        when(loans.findHistoryByMemberId(1L)).thenReturn(List.of(loan("1.25"), loan(null), loan("0.00"), loan("10.00")));

        assertThat(service.balanceOf(1L)).isEqualTo(new BigDecimal("11.25"));
    }

    @Test
    void paymentsAreTakenOffTheFees() {
        when(loans.findHistoryByMemberId(1L)).thenReturn(List.of(loan("1.25"), loan("10.00")));
        when(ledger.totalPaidBy(1L)).thenReturn(new BigDecimal("11.25"));

        assertThat(service.balanceOf(1L)).isEqualTo(new BigDecimal("0.00"));
        assertThat(service.balanceOf(1L).scale()).isEqualTo(2);
    }
}
