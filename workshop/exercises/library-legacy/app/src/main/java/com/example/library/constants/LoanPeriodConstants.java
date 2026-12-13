package com.example.library.constants;

public final class LoanPeriodConstants {

    public static final String FIELD_LOAN_DAYS = "loanDays";
    public static final int DEFAULT_LOAN_DAYS = 14;
    public static final int MIN_LOAN_DAYS = 1;
    public static final int MAX_LOAN_DAYS = 28;
    public static final String LOAN_DAYS_MESSAGE = "must be within the allowed loan period in days";
    public static final String LOAN_DAYS_RANGE_MESSAGE = "must be between %d and %d days";

    private LoanPeriodConstants() {
    }
}
