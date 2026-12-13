package com.example.library.history.v2;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.example.library.domain.Loan;
import com.example.library.repository.LoanRepository;
import com.example.library.service.CopyService;
import com.example.library.service.MemberService;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** V2 read path: a scope-keyed table of loaders, each checking that its subject exists before reading. */
@Component
@Transactional(readOnly = true)
public class LoanHistoryReaderV2 implements LoanHistoryReader {

    private final Map<LoanHistoryScope, Function<Long, List<Loan>>> loaders = new EnumMap<>(LoanHistoryScope.class);

    public LoanHistoryReaderV2(LoanRepository loans, CopyService copyService, MemberService memberService) {
        loaders.put(LoanHistoryScope.COPY, copyId -> {
            copyService.getRequired(copyId);
            return loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(copyId);
        });
        loaders.put(LoanHistoryScope.MEMBER, memberId -> {
            memberService.getRequired(memberId);
            return loans.findHistoryByMemberId(memberId);
        });
    }

    @Override
    public List<Loan> read(LoanHistoryQuery query) {
        return loaders.get(query.scope()).apply(query.subjectId());
    }
}
