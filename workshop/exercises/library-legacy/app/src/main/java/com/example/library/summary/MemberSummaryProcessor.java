package com.example.library.summary;

import java.math.BigDecimal;

import com.example.library.balance.MemberBalanceResolver;
import com.example.library.domain.Member;
import com.example.library.lending.Processor;
import com.example.library.reservation.ReservationRepository;
import com.example.library.service.CopyService;

import org.springframework.stereotype.Component;

/**
 * Counts on loan first and overdue second: an overdue copy is always on loan, and a copy returned in between can only
 * lower the overdue count, so the overdue number never exceeds the on-loan number.
 */
@Component
public class MemberSummaryProcessor implements Processor<MemberSummaryCommand, MemberSummaryView> {

    private final CopyService copyService;
    private final ReservationRepository reservations;
    private final MemberBalanceResolver balanceResolver;
    private final LoansRemainingCalculator loansRemaining;

    public MemberSummaryProcessor(CopyService copyService, ReservationRepository reservations,
            MemberBalanceResolver balanceResolver, LoansRemainingCalculator loansRemaining) {
        this.copyService = copyService;
        this.reservations = reservations;
        this.balanceResolver = balanceResolver;
        this.loansRemaining = loansRemaining;
    }

    @Override
    public MemberSummaryView process(MemberSummaryCommand command) {
        Member member = command.member();
        Long memberId = member.getId();
        long onLoan = copyService.countCheckedOutBy(memberId);
        long overdue = copyService.countOverdueBy(memberId, command.now());
        long waiting = reservations.countByMemberId(memberId);
        BigDecimal balance = balanceResolver.balanceOf(member);
        return new MemberSummaryView(memberId, onLoan, overdue, waiting, balance, loansRemaining.remaining(member.getType(), onLoan));
    }
}
