package com.example.library.summary;

import org.springframework.stereotype.Component;

@Component
public class MemberSummaryMapper {

    public MemberSummaryResponse toResponse(MemberSummaryView view) {
        return new MemberSummaryResponse(view.memberId(), view.copiesOnLoan(), view.overdueCopies(),
                view.reservationsWaiting(), view.balance(), view.loansRemaining());
    }
}
