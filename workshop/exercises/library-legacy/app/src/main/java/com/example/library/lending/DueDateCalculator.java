package com.example.library.lending;

import java.time.Instant;

public interface DueDateCalculator {

    Instant dueAt(Instant checkedOutAt, long loanDays);
}
