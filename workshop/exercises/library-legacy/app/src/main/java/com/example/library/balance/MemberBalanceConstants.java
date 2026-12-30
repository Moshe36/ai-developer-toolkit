package com.example.library.balance;

import java.math.BigDecimal;

import com.example.library.constants.LateFeeConstants;

public final class MemberBalanceConstants {

    public static final String V2_ENABLED_PROPERTY = "library.balance.v2-enabled";
    public static final BigDecimal EMPTY_BALANCE = LateFeeConstants.NO_FEE;
    public static final String INVALID_BALANCE_MESSAGE = "Member %d has an invalid balance: %s";

    private MemberBalanceConstants() {
    }
}

