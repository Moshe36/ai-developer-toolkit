package com.example.library.constants;

import com.example.library.domain.MemberType;

public final class MemberTypeConstants {

    public static final String FIELD = "type";
    public static final MemberType DEFAULT_TYPE = MemberType.STANDARD;
    public static final String RULE = "must be one of STANDARD, SENIOR, STAFF";
    public static final String INVALID_TYPE_MESSAGE = RULE;

    private MemberTypeConstants() {
    }
}
