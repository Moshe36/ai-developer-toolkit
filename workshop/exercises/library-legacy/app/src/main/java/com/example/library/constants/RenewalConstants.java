package com.example.library.constants;

public final class RenewalConstants {

    public static final int DEFAULT_MAX_RENEWALS = 2;
    public static final int DEFAULT_EXTENSION_DAYS = 14;
    public static final String RENEWAL_LIMIT_MESSAGE = "Copy %d has already been renewed %d times.";
    public static final String LOAN_OVERDUE_MESSAGE = "The loan of copy %d is overdue and cannot be renewed.";

    private RenewalConstants() {
    }
}