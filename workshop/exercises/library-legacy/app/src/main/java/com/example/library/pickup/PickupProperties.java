package com.example.library.pickup;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Pickup list settings bound from {@code library.pickup} in application.yml. */
@ConfigurationProperties(prefix = PickupConstants.PROPERTY_PREFIX)
public class PickupProperties {

    private boolean v2Enabled;

    public boolean isV2Enabled() {
        return v2Enabled;
    }

    public void setV2Enabled(boolean v2Enabled) {
        this.v2Enabled = v2Enabled;
    }
}
