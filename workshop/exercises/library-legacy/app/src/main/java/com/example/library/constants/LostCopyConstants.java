package com.example.library.constants;

import java.math.BigDecimal;

public final class LostCopyConstants {

    public static final String PATH = "/copies/{copyId}/lost";
    public static final BigDecimal DEFAULT_REPLACEMENT_FEE = new BigDecimal("15.00");

    public static final String NO_OPEN_LOAN_TO_MARK_LOST_MESSAGE = "Copy %d has no open loan record to mark lost.";
    public static final String NO_LOAN_AFTER_LOST_MESSAGE = "Copy %d has no loan after LOST";
    public static final String LOAN_NOT_LOST_MESSAGE = "Loan %d is not closed as lost with a replacement fee after LOST";
    public static final String BALANCE_MISSING_REPLACEMENT_FEE_MESSAGE =
            "Balance %s of member %d does not include the replacement fee of loan %d after LOST";

    private LostCopyConstants() {
    }
}
