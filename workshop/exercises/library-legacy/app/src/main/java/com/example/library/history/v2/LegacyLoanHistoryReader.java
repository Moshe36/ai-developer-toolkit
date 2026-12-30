package com.example.library.history.v2;

import java.util.List;

import com.example.library.domain.Loan;
import com.example.library.history.LoanHistoryService;

/** Adapter that keeps the original {@link LoanHistoryService} read path reachable through the V2 contract. */
public class LegacyLoanHistoryReader implements LoanHistoryReader {

    private final LoanHistoryService history;

    public LegacyLoanHistoryReader(LoanHistoryService history) {
        this.history = history;
    }

    @Override
    public List<Loan> read(LoanHistoryQuery query) {
        return switch (query.scope()) {
            case COPY -> history.listForCopy(query.subjectId());
            case MEMBER -> history.listForMember(query.subjectId());
        };
    }
}
