package com.example.library.balance;

import java.math.BigDecimal;

import com.example.library.domain.Member;

/** Answers the outstanding late-fee balance of a member. */
public interface MemberBalanceService {

    BigDecimal balanceOf(Long memberId);

    BigDecimal balanceOf(Member member);
}
