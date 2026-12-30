package com.example.library.balance;

import java.math.BigDecimal;

import com.example.library.payment.PaymentLedgerService;
import com.example.library.repository.LoanRepository;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Legacy path (default): sums the stored late and replacement fees of a member's loans in the database and takes off what the member has
 * paid. Loans still on loan have no fee and add nothing.
 */
@Service
@ConditionalOnProperty(name = MemberBalanceConstants.V2_ENABLED_PROPERTY, havingValue = "false", matchIfMissing = true)
@Transactional(readOnly = true)
public class MemberBalanceServiceImpl extends AbstractLoanBackedMemberBalanceService {

    public MemberBalanceServiceImpl(LoanRepository loans, PaymentLedgerService ledger) {
        super(loans, ledger);
    }

    @Override
    public BigDecimal balanceOf(Long memberId) {
        return MemberBalanceUtils.outstanding(MemberBalanceUtils.feesOrEmpty(loans.sumChargesByMemberId(memberId)), totalPaidBy(memberId));
    }
}

