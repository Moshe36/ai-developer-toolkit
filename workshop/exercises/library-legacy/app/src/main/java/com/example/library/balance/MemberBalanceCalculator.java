package com.example.library.balance;

import java.math.BigDecimal;
import java.util.Collection;

import com.example.library.domain.Loan;

/** Strategy deciding how a member's loan fees and payments make up the outstanding balance. */
public interface MemberBalanceCalculator {

    BigDecimal outstandingFor(Collection<Loan> loans, BigDecimal totalPaid);
}
