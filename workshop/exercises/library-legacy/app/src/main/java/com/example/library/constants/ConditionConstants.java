package com.example.library.constants;

import com.example.library.domain.CopyCondition;

public final class ConditionConstants {

    public static final String FIELD = "condition";
    public static final CopyCondition DEFAULT_CONDITION = CopyCondition.GOOD;
    public static final String PROPERTY_PREFIX = "library.condition";
    public static final String V2_ENABLED_PROPERTY = "library.condition.v2-enabled";
    public static final String MAPPER_V2_ENABLED_PROPERTY = "library.condition.mapper-v2-enabled";
    public static final String PROCESSOR_V2_ENABLED_PROPERTY = "library.condition.processor-v2-enabled";
    public static final String LISTENER_V2_ENABLED_PROPERTY = "library.condition.listener-v2-enabled";
    public static final String RULE = "must be one of GOOD, WORN, DAMAGED";
    public static final String INVALID_CONDITION_MESSAGE = RULE;
    public static final String LOAN_CONDITION_MISMATCH_MESSAGE =
            "Loan %d of copy %d has condition %s after a return that recorded %s.";
    public static final String COPY_CONDITION_MISMATCH_MESSAGE =
            "Copy %d has condition %s after a return that recorded %s.";

    private ConditionConstants() {
    }
}