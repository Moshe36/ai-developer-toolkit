package com.example.library.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.library.domain.CopyCondition;

public record LoanResponse(Long id, Long copyId, Long memberId, Instant checkedOutAt, Instant dueAt,
        Instant returnedAt, BigDecimal lateFee, boolean lost, BigDecimal replacementFee,
        CopyCondition condition) {

    /** A loan without a recorded condition (still on loan, lost, or returned before conditions existed). */
    public LoanResponse(Long id, Long copyId, Long memberId, Instant checkedOutAt, Instant dueAt,
            Instant returnedAt, BigDecimal lateFee, boolean lost, BigDecimal replacementFee) {
        this(id, copyId, memberId, checkedOutAt, dueAt, returnedAt, lateFee, lost, replacementFee, null);
    }

    /** A loan that was not closed as lost: {@code lost} is false and there is no replacement fee. */
    public LoanResponse(Long id, Long copyId, Long memberId, Instant checkedOutAt, Instant dueAt,
            Instant returnedAt, BigDecimal lateFee) {
        this(id, copyId, memberId, checkedOutAt, dueAt, returnedAt, lateFee, false, null);
    }

    public LoanResponse(Long id, Long copyId, Long memberId, Instant checkedOutAt, Instant dueAt,
            Instant returnedAt) {
        this(id, copyId, memberId, checkedOutAt, dueAt, returnedAt, null);
    }
}
