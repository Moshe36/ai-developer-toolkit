package com.example.library.constants;

import com.example.library.domain.MemberType;

public final class LoanLimitConstants {

    public static final String FIELD_MEMBER_ID = "memberId";
    public static final int DEFAULT_MAX_CHECKED_OUT = 5;
    public static final int DEFAULT_SENIOR_MAX_CHECKED_OUT = 8;
    public static final int DEFAULT_STAFF_MAX_CHECKED_OUT = 12;
    public static final String LIMIT_REACHED_MESSAGE = "Member %d already has %d copies checked out.";

    /** Built-in limit of a type when application.yml names none; STANDARD follows {@code max-checked-out}. */
    public static int defaultFor(MemberType type) {
        return switch (type) {
            case STANDARD -> DEFAULT_MAX_CHECKED_OUT;
            case SENIOR -> DEFAULT_SENIOR_MAX_CHECKED_OUT;
            case STAFF -> DEFAULT_STAFF_MAX_CHECKED_OUT;
        };
    }

    private LoanLimitConstants() {
    }
}
