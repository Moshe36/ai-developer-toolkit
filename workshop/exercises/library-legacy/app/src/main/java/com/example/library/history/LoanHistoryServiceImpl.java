package com.example.library.history;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.example.library.constants.ConditionConstants;
import com.example.library.constants.LateFeeConstants;
import com.example.library.constants.LostCopyConstants;
import com.example.library.domain.CopyCondition;
import com.example.library.domain.Loan;
import com.example.library.latefee.FullDayLateFeeCalculator;
import com.example.library.latefee.LateFeeCalculator;
import com.example.library.latefee.LateFeeHelper;
import com.example.library.latefee.LateFeeProperties;
import com.example.library.overdue.FullDaysOverdueCalculator;
import com.example.library.repository.LoanRepository;
import com.example.library.service.AbstractBaseEntityServiceImpl;
import com.example.library.service.CopyService;
import com.example.library.service.MemberService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoanHistoryServiceImpl extends AbstractBaseEntityServiceImpl<Loan, Long> implements LoanHistoryService {

    private final LoanRepository loanRepository;
    private final CopyService copyService;
    private final MemberService memberService;
    private final LateFeeCalculator lateFees;

    public LoanHistoryServiceImpl(LoanRepository repository, CopyService copyService, MemberService memberService) {
        this(repository, copyService, memberService,
                new FullDayLateFeeCalculator(new LateFeeProperties(), new FullDaysOverdueCalculator()));
    }

    @Autowired
    public LoanHistoryServiceImpl(LoanRepository repository, CopyService copyService, MemberService memberService,
            LateFeeCalculator lateFees) {
        super(repository, "Loan");
        this.loanRepository = repository;
        this.copyService = copyService;
        this.memberService = memberService;
        this.lateFees = lateFees;
    }

    @Override
    @Transactional
    public Loan open(Long copyId, Long memberId, Instant checkedOutAt, Instant dueAt) {
        if (loanRepository.findByCopyIdAndReturnedAtIsNull(copyId).isPresent()) {
            throw new IllegalStateException(String.format(LateFeeConstants.OPEN_LOAN_EXISTS_MESSAGE, copyId));
        }
        Loan loan = new Loan();
        loan.setCopyId(copyId);
        loan.setMemberId(memberId);
        loan.setCheckedOutAt(checkedOutAt);
        loan.setDueAt(dueAt);
        return loanRepository.save(loan);
    }

    @Override
    @Transactional
    public Loan extend(Long copyId, Instant dueAt) {
        Loan loan = loanRepository.findByCopyIdAndReturnedAtIsNull(copyId).orElseThrow(() -> new IllegalStateException(
                String.format(LateFeeConstants.NO_OPEN_LOAN_TO_RENEW_MESSAGE, copyId)));
        loan.setDueAt(dueAt);
        return loanRepository.save(loan);
    }

    @Override
    @Transactional
    public Loan close(Long copyId, Instant returnedAt, CopyCondition condition) {
        Loan loan = loanRepository.findByCopyIdAndReturnedAtIsNull(copyId).orElseThrow(() -> new IllegalStateException(
                String.format(LateFeeConstants.NO_OPEN_LOAN_TO_COMPLETE_MESSAGE, copyId)));
        Loan settled = LateFeeHelper.settle(loan, returnedAt, lateFees);
        settled.setCondition(condition == null ? ConditionConstants.DEFAULT_CONDITION : condition);
        return loanRepository.save(settled);
    }

    @Override
    @Transactional
    public Loan markLost(Long copyId, Instant reportedAt, BigDecimal replacementFee) {
        Loan loan = loanRepository.findByCopyIdAndReturnedAtIsNull(copyId).orElseThrow(() -> new IllegalStateException(
                String.format(LostCopyConstants.NO_OPEN_LOAN_TO_MARK_LOST_MESSAGE, copyId)));
        return loanRepository.save(LateFeeHelper.settleLost(loan, reportedAt, replacementFee));
    }

    @Override
    public List<Loan> listForCopy(Long copyId) {
        copyService.getRequired(copyId);
        return loanRepository.findByCopyIdOrderByCheckedOutAtDescIdDesc(copyId);
    }

    @Override
    public List<Loan> listForMember(Long memberId) {
        memberService.getRequired(memberId);
        return loanRepository.findHistoryByMemberId(memberId);
    }
}
