package com.example.library.damaged;

import com.example.library.domain.CopyCondition;
import com.example.library.domain.CopyStatus;

public final class DamagedCopiesConstants {

    public static final String PATH = "/copies/damaged";
    public static final CopyCondition LISTED_CONDITION = CopyCondition.DAMAGED;
    public static final CopyStatus EXCLUDED_STATUS = CopyStatus.RETIRED;

    private DamagedCopiesConstants() {
    }
}