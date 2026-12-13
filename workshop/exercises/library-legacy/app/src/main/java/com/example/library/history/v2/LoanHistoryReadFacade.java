package com.example.library.history.v2;

import java.util.List;

import com.example.library.domain.Loan;
import com.example.library.history.LoanHistoryService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Strangler facade: routes loan history reads to the legacy or the V2 reader by {@code library.history.v2-enabled}. */
@Component
@Transactional(readOnly = true)
public class LoanHistoryReadFacade {

    private final LoanHistoryReader legacy;
    private final LoanHistoryReader v2;
    private final boolean v2Enabled;

    @Autowired
    public LoanHistoryReadFacade(LoanHistoryService history, LoanHistoryReaderV2 v2,
            @Value("${library.history.v2-enabled:false}") boolean v2Enabled) {
        this(new LegacyLoanHistoryReader(history), v2, v2Enabled);
    }

    public LoanHistoryReadFacade(LoanHistoryReader legacy, LoanHistoryReader v2, boolean v2Enabled) {
        this.legacy = legacy;
        this.v2 = v2;
        this.v2Enabled = v2Enabled;
    }

    public List<Loan> read(LoanHistoryQuery query) {
        return (v2Enabled ? v2 : legacy).read(query);
    }
}
