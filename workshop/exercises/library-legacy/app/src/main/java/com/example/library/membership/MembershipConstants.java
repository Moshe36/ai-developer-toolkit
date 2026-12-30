package com.example.library.membership;

public final class MembershipConstants {

    public static final String PROPERTY_PREFIX = "library.membership";
    public static final String FIELD_EXPIRES_AT = "expiresAt";
    public static final String FIELD_MEMBER_ID = "memberId";
    public static final String EXPIRES_AT_FORMAT_RULE = "must be an ISO-8601 instant";
    public static final String EXPIRES_AT_FUTURE_RULE = "must be in the future";
    public static final int DEFAULT_VALIDITY_YEARS = 1;

    private MembershipConstants() {
    }
}
