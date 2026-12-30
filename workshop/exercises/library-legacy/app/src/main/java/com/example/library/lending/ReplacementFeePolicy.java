package com.example.library.lending;

import java.math.BigDecimal;

/** Source of the fee charged to a member whose borrowed copy is reported lost. */
public interface ReplacementFeePolicy {

    BigDecimal replacementFee();
}
