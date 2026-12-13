package com.example.library.constants;

import java.math.BigDecimal;

public final class LateFeeConstants {

    public static final String PROPERTY_PREFIX = "library.late-fee";
    public static final String ENABLED_PROPERTY = PROPERTY_PREFIX + ".enabled";
    public static final BigDecimal DEFAULT_RATE_PER_DAY = new BigDecimal("0.25");
    public static final BigDecimal DEFAULT_MAX_FEE = new BigDecimal("10.00");
    public static final int FEE_SCALE = 2;
    public static final BigDecimal NO_FEE = BigDecimal.ZERO.setScale(FEE_SCALE);

    public static final String NO_LOAN_AFTER_RETURN_MESSAGE = "Copy %d has no loan after RETURN";
    public static final String INVALID_FEE_AFTER_RETURN_MESSAGE = "Loan %d has no valid late fee after RETURN, maximum %s";
    public static final String BALANCE_MISSING_FEE_MESSAGE = "Balance %s of member %d does not include the fee of loan %d after RETURN";
    public static final String OPEN_LOAN_EXISTS_MESSAGE = "Copy %d already has an open loan record.";
    public static final String NO_OPEN_LOAN_TO_RENEW_MESSAGE = "Copy %d has no open loan record to renew.";
    public static final String NO_OPEN_LOAN_TO_COMPLETE_MESSAGE = "Copy %d has no open loan record to complete.";

    private LateFeeConstants() {
    }
}
