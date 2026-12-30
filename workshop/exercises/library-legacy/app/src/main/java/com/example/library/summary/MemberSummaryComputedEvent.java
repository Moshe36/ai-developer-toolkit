package com.example.library.summary;

import com.example.library.domain.MemberType;

public record MemberSummaryComputedEvent(Long memberId, MemberType memberType, long copiesOnLoan, long overdueCopies,
        long loansRemaining) {
}
