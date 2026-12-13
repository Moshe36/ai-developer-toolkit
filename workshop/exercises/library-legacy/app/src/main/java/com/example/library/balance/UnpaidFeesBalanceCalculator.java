package com.example.library.balance;

import java.math.BigDecimal;
import java.util.Collection;

import com.example.library.domain.Loan;

import org.springframework.stereotype.Component;

/** Every recorded fee counts and the member's payments are taken off it; loans without a fee add nothing. */
@Component
public class UnpaidFeesBalanceCalculator implements MemberBalanceCalculator {

    @Override
    public BigDecimal outstandingFor(Collection<Loan> loans, BigDecimal totalPaid) {
        return MemberBalanceUtils.outstanding(loans, totalPaid);
    }
}

