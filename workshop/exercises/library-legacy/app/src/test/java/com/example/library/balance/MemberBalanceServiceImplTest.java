package com.example.library.balance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import com.example.library.domain.Member;
import com.example.library.payment.PaymentLedgerService;
import com.example.library.repository.LoanRepository;

import org.junit.jupiter.api.Test;

class MemberBalanceServiceImplTest {

    private final LoanRepository loans = mock(LoanRepository.class);
    private final PaymentLedgerService ledger = mock(PaymentLedgerService.class);
    private final MemberBalanceServiceImpl service = new MemberBalanceServiceImpl(loans, ledger);

    {
        when(ledger.totalPaidBy(org.mockito.ArgumentMatchers.anyLong())).thenReturn(new BigDecimal("0.00"));
    }

    @Test
    void memberWithoutFeesHasZeroBalanceWithTwoDecimals() {
        when(loans.sumChargesByMemberId(4L)).thenReturn(null);

        assertThat(service.balanceOf(4L)).isEqualTo(new BigDecimal("0.00"));
        assertThat(service.balanceOf(4L).scale()).isEqualTo(2);
    }

    @Test
    void balanceIsTheSumReturnedByTheRepository() {
        when(loans.sumChargesByMemberId(4L)).thenReturn(new BigDecimal("12.75"));

        assertThat(service.balanceOf(4L)).isEqualTo(new BigDecimal("12.75"));
    }

    @Test
    void balanceOfMemberUsesTheMemberId() {
        Member member = new Member();
        member.setId(9L);
        when(loans.sumChargesByMemberId(9L)).thenReturn(new BigDecimal("0.25"));

        assertThat(new MemberBalanceResolver(service).balanceOf(member)).isEqualTo(new BigDecimal("0.25"));
        verify(loans).sumChargesByMemberId(9L);
    }

    @Test
    void paymentsAreTakenOffTheFees() {
        when(loans.sumChargesByMemberId(4L)).thenReturn(new BigDecimal("12.75"));
        when(ledger.totalPaidBy(4L)).thenReturn(new BigDecimal("2.50"));

        assertThat(service.balanceOf(4L)).isEqualTo(new BigDecimal("10.25"));
    }

    @Test
    void fullyPaidMemberHasZeroBalanceWithTwoDecimals() {
        when(loans.sumChargesByMemberId(4L)).thenReturn(new BigDecimal("1.00"));
        when(ledger.totalPaidBy(4L)).thenReturn(new BigDecimal("1.00"));

        assertThat(service.balanceOf(4L)).isEqualTo(new BigDecimal("0.00"));
        assertThat(service.balanceOf(4L).scale()).isEqualTo(2);
    }
}
