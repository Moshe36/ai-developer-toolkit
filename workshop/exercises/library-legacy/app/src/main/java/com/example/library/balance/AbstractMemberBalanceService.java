package com.example.library.balance;

import java.math.BigDecimal;

import com.example.library.domain.Member;

/** Shared member-based entry point for the balance services; subclasses decide how the amount is computed. */
public abstract class AbstractMemberBalanceService implements MemberBalanceService {

    @Override
    public abstract BigDecimal balanceOf(Long memberId);

    @Override
    public BigDecimal balanceOf(Member member) {
        return balanceOf(member.getId());
    }
}
