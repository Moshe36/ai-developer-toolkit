package com.example.library.constants;

import com.example.library.domain.CopyStatus;

public final class OverdueConstants {

    public static final String PATH = "/copies/overdue";
    public static final CopyStatus REPORTED_STATUS = CopyStatus.CHECKED_OUT;
    public static final String FIELD_MEMBER_ID = "memberId";
    public static final String MEMBER_BLOCKED_MESSAGE = "Member %d has overdue copies and cannot check out more.";

    private OverdueConstants() {
    }
}
