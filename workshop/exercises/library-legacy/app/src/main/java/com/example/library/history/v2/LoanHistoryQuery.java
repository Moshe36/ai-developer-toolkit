package com.example.library.history.v2;

public record LoanHistoryQuery(LoanHistoryScope scope, Long subjectId) {

    public static LoanHistoryQuery forCopy(Long copyId) {
        return new LoanHistoryQuery(LoanHistoryScope.COPY, copyId);
    }

    public static LoanHistoryQuery forMember(Long memberId) {
        return new LoanHistoryQuery(LoanHistoryScope.MEMBER, memberId);
    }
}
