package com.example.library.constants;

import java.math.BigDecimal;

public final class FeeLimitConstants {

    public static final String FIELD_MEMBER_ID = "memberId";
    public static final BigDecimal DEFAULT_FEE_LIMIT = new BigDecimal("5.00");
    public static final String MEMBER_BLOCKED_MESSAGE = "Member %d owes %s, which is at or above the fee limit of %s, and cannot check out more.";
    public static final String FEE_LIMIT_EXCEEDED_AFTER_CHECKOUT_MESSAGE = "Member %d owes %s after checkout of copy %d, fee limit is %s.";

    private FeeLimitConstants() {
    }
}
