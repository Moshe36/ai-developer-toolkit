package com.example.library.summary;

import java.math.BigDecimal;

public record MemberSummaryResponse(Long memberId, long copiesOnLoan, long overdueCopies, long reservationsWaiting,
        BigDecimal balance, long loansRemaining) {
}
