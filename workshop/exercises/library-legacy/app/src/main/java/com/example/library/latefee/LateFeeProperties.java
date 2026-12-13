package com.example.library.latefee;

import java.math.BigDecimal;

import com.example.library.constants.LateFeeConstants;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Late fee rule bound from {@code library.late-fee} in application.yml. */
@ConfigurationProperties(prefix = LateFeeConstants.PROPERTY_PREFIX)
public class LateFeeProperties {

    private boolean enabled = true;
    private BigDecimal ratePerDay = LateFeeConstants.DEFAULT_RATE_PER_DAY;
    private BigDecimal maxFee = LateFeeConstants.DEFAULT_MAX_FEE;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public BigDecimal getRatePerDay() {
        return ratePerDay;
    }

    public void setRatePerDay(BigDecimal ratePerDay) {
        this.ratePerDay = ratePerDay;
    }

    public BigDecimal getMaxFee() {
        return maxFee;
    }

    public void setMaxFee(BigDecimal maxFee) {
        this.maxFee = maxFee;
    }
}
