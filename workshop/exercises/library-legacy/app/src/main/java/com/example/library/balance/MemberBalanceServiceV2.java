package com.example.library.balance;

import java.math.BigDecimal;

import com.example.library.payment.PaymentLedgerService;
import com.example.library.repository.LoanRepository;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * V2 path, selected with {@code library.balance.v2-enabled=true}: reads the member's loans and total payments and lets the
 * {@link MemberBalanceCalculator} work out the balance. Gives the same result as {@link MemberBalanceServiceImpl}.
 */
@Service
@ConditionalOnProperty(name = MemberBalanceConstants.V2_ENABLED_PROPERTY, havingValue = "true")
@Transactional(readOnly = true)
public class MemberBalanceServiceV2 extends AbstractLoanBackedMemberBalanceService {

    private final MemberBalanceCalculator calculator;

    public MemberBalanceServiceV2(LoanRepository loans, PaymentLedgerService ledger, MemberBalanceCalculator calculator) {
        super(loans, ledger);
        this.calculator = calculator;
    }

    @Override
    public BigDecimal balanceOf(Long memberId) {
        return calculator.outstandingFor(loans.findHistoryByMemberId(memberId), totalPaidBy(memberId));
    }
}

