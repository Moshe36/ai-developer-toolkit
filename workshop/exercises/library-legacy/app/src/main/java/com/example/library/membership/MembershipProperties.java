package com.example.library.membership;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Membership settings bound from {@code library.membership} in application.yml. */
@ConfigurationProperties(prefix = MembershipConstants.PROPERTY_PREFIX)
public class MembershipProperties {

    private int defaultYears = MembershipConstants.DEFAULT_VALIDITY_YEARS;

    public int getDefaultYears() {
        return defaultYears;
    }

    public void setDefaultYears(int defaultYears) {
        this.defaultYears = defaultYears;
    }
}
