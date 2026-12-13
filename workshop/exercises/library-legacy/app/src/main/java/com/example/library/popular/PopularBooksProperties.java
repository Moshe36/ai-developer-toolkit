package com.example.library.popular;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Popular books rule bound from {@code library.popular} in application.yml. */
@ConfigurationProperties(prefix = PopularBooksConstants.PROPERTY_PREFIX)
public class PopularBooksProperties {

    private int defaultRangeDays = PopularBooksConstants.DEFAULT_RANGE_DAYS;

    private boolean v2Enabled;

    private boolean timingEnabled = true;

    public boolean isTimingEnabled() {
        return timingEnabled;
    }

    public void setTimingEnabled(boolean timingEnabled) {
        this.timingEnabled = timingEnabled;
    }

    public boolean isV2Enabled() {
        return v2Enabled;
    }

    public void setV2Enabled(boolean v2Enabled) {
        this.v2Enabled = v2Enabled;
    }

    public int getDefaultRangeDays() {
        return defaultRangeDays;
    }

    public void setDefaultRangeDays(int defaultRangeDays) {
        this.defaultRangeDays = defaultRangeDays;
    }
}
