package com.example.library.balance;

import java.math.BigDecimal;

import com.example.library.domain.Member;

import org.springframework.stereotype.Component;

/** Provides the {@code balance} shown on member responses, next to {@code MemberBlockedResolver}'s flag. */
@Component
public class MemberBalanceResolver {

    private final MemberBalanceService service;

    public MemberBalanceResolver(MemberBalanceService service) {
        this.service = service;
    }

    public BigDecimal balanceOf(Member member) {
        return MemberBalanceUtils.requireValid(member, service.balanceOf(member));
    }
}

