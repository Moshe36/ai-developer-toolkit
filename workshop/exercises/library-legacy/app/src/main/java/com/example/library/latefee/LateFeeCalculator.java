package com.example.library.latefee;

import java.math.BigDecimal;
import java.time.Instant;

/** Works out the fee recorded on a loan when its copy is returned. */
public interface LateFeeCalculator {

    BigDecimal calculate(Instant dueAt, Instant returnedAt);
}
