package com.example.library.summary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.library.balance.MemberBalanceResolver;
import com.example.library.domain.Member;
import com.example.library.domain.MemberType;
import com.example.library.lending.LoanLimitRule;
import com.example.library.reservation.ReservationRepository;
import com.example.library.service.CopyService;

import org.junit.jupiter.api.Test;

class MemberSummaryProcessorTest {

    private static final Instant NOW = Instant.parse("2026-12-03T08:51:55Z");

    private final CopyService copyService = mock(CopyService.class);
    private final ReservationRepository reservations = mock(ReservationRepository.class);
    private final MemberBalanceResolver balances = mock(MemberBalanceResolver.class);
    private final LoanLimitRule rule = mock(LoanLimitRule.class);
    private final MemberSummaryProcessor processor = new MemberSummaryProcessor(copyService, reservations, balances,
            new LimitBasedLoansRemainingCalculator(rule));

    private Member member(long id) {
        Member member = new Member();
        member.setId(id);
        return member;
    }

    @Test
    void combinesTheCountsTheBalanceAndTheRemainingLoans() {
        Member member = member(4L);
        when(rule.maxCheckedOut(MemberType.STANDARD)).thenReturn(5);
        when(copyService.countCheckedOutBy(4L)).thenReturn(2L);
        when(copyService.countOverdueBy(4L, NOW)).thenReturn(1L);
        when(reservations.countByMemberId(4L)).thenReturn(3L);
        when(balances.balanceOf(member)).thenReturn(new BigDecimal("0.75"));

        MemberSummaryView view = processor.process(new MemberSummaryCommand(member, NOW));

        assertThat(view).isEqualTo(new MemberSummaryView(4L, 2, 1, 3, new BigDecimal("0.75"), 3));
    }

    @Test
    void remainingLoansFollowTheMembersType() {
        Member member = member(4L);
        member.setType(MemberType.SENIOR);
        when(rule.maxCheckedOut(MemberType.SENIOR)).thenReturn(8);
        when(copyService.countCheckedOutBy(4L)).thenReturn(2L);
        when(balances.balanceOf(member)).thenReturn(BigDecimal.ZERO);

        assertThat(processor.process(new MemberSummaryCommand(member, NOW)).loansRemaining()).isEqualTo(6);
    }

    @Test
    void remainingLoansStopAtZero() {
        when(rule.maxCheckedOut()).thenReturn(5);
        LoansRemainingCalculator calculator = new LimitBasedLoansRemainingCalculator(rule);

        assertThat(calculator.remaining(0)).isEqualTo(5);
        assertThat(calculator.remaining(5)).isZero();
        assertThat(calculator.remaining(7)).isZero();
    }
}
