package com.example.library.balance;

import java.math.BigDecimal;

import com.example.library.payment.PaymentLedgerService;
import com.example.library.repository.LoanRepository;

/** Base for the balance services that read a member's loans and payments; subclasses decide how the amount is computed. */
public abstract class AbstractLoanBackedMemberBalanceService extends AbstractMemberBalanceService {

    protected final LoanRepository loans;
    protected final PaymentLedgerService ledger;

    protected AbstractLoanBackedMemberBalanceService(LoanRepository loans, PaymentLedgerService ledger) {
        this.loans = loans;
        this.ledger = ledger;
    }

    protected BigDecimal totalPaidBy(Long memberId) {
        return ledger.totalPaidBy(memberId);
    }
}
