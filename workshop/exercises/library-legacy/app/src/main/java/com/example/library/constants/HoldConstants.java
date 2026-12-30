package com.example.library.constants;

public final class HoldConstants {

    public static final String FIELD_MEMBER_ID = "memberId";
    public static final int DEFAULT_HOLD_DAYS = 3;
    public static final long DEFAULT_EXPIRY_INTERVAL_MS = 60_000L;
    public static final String COPY_HELD_MESSAGE = "Copy %d is held for another member.";

    private HoldConstants() {
    }
}
