package com.example.library.pickup;

import com.example.library.domain.CopyStatus;

public final class PickupConstants {

    public static final String PATH = "/copies/held";
    public static final CopyStatus REPORTED_STATUS = CopyStatus.HELD;
    public static final String PROPERTY_PREFIX = "library.pickup";
    public static final String V2_ENABLED_PROPERTY = "library.pickup.v2-enabled";

    private PickupConstants() {
    }
}
